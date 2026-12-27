"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const p = require("./polls_policy");
const NOW = 1794500000000;
const poll = {
  published:true,status:"active", question:"Community preference?",
  options:["Yes", "No", "Maybe"], audienceType:"taluka", audienceValue:"Bhuj",
  startAtMs:NOW-10000,endAtMs:NOW+10000,anonymous:true,showResultsBeforeClose:false
};
const member = {taluka:"Bhuj", samaj:"Saiyad", cityVillage:"Madhapar"};

test("public listing requires published validated data and selected audience",()=>{
  assert.equal(p.validStoredPoll(poll),true);
  assert.equal(p.eligibleAudience(poll,member),true);
  assert.equal(p.eligibleAudience(poll,{...member,taluka:"Mandvi"}),false);
  assert.equal(p.eligibleAudience({...poll,published:false},member),false);
  assert.equal(p.eligibleAudience({...poll,options:["Yes","Yes"]},member),false);
  assert.equal(p.eligibleAudience({...poll,audienceType:"invalid"},member),false);
});
test("start/end/closed status controls voting independently of requested flags",()=>{
  assert.equal(p.pollState(poll,member,false,NOW).canVote,true);
  assert.equal(p.pollState(poll,member,true,NOW).canVote,false);
  assert.equal(p.pollState(poll,member,false,NOW-20000).canVote,false);
  assert.equal(p.pollState(poll,member,false,NOW+20000).canVote,false);
  assert.equal(p.pollState({...poll,status:"closed"},member,false,NOW).canVote,false);
  assert.equal(p.pollState(poll,{taluka:"Mandvi"},false,NOW),null);
});
test("results only appear by publisher choice or after poll closes/expires",()=>{
  assert.equal(p.pollState(poll,member,false,NOW).resultsVisible,false);
  assert.equal(p.pollState({...poll,showResultsBeforeClose:true},member,false,NOW).resultsVisible,true);
  assert.equal(p.pollState(poll,member,false,NOW+20000).resultsVisible,true);
  assert.equal(p.pollState({...poll,status:"closed"},member,false,NOW).resultsVisible,true);
});
test("public poll projection is restricted to necessary fields",()=>{
  const row = p.publicPoll("poll_A", {...poll,createdByUid:"privateUid",votes:{A:2}},p.pollState(poll,member,false,NOW));
  assert.equal(row.id,"poll_A");
  assert.equal(row.canVote,true);
  assert.equal(Object.hasOwn(row,"createdByUid"),false);
  assert.equal(Object.hasOwn(row,"votes"),false);
  assert.equal(p.publicPoll("id/with/slash",poll,p.pollState(poll,member,false,NOW)),null);
});
test("option selection requires exact approved choice; no duplicate labels",()=>{
  assert.equal(p.selectedIndex(poll,"Maybe"),2);
  assert.equal(p.selectedIndex(poll,"maybe"),-1);
  assert.equal(p.selectedIndex(poll,"Private"),-1);
  assert.equal(p.validOptions(["A", "a"]),false);
  assert.equal(p.validOptions(["A"]),false);
  assert.equal(p.validOptions(Array(7).fill("x")),false);
  assert.equal(p.validOptions(["x", "\u0000"]),false);
});
test("deterministic hashed vote-shard avoids predictable UID-prefix assignment",()=>{
  const a=p.voteShard("firebase-uid-1"), b=p.voteShard("firebase-uid-2");
  assert.ok(a>=0&&a<p.SHARD_COUNT);assert.ok(b>=0&&b<p.SHARD_COUNT);
  assert.equal(p.voteShard("firebase-uid-1"),a);
  assert.equal(p.voteShard(""),null);
});
test("votes aggregate consistently and cannot accept forged/negative totals",()=>{
  assert.deepEqual(p.aggregateVotes([{totalVotes:3,o0:1,o1:2},{totalVotes:2,o0:2,o2:0}],poll.options),{
    voteCounts:{Yes:3,No:2,Maybe:0},totalVotes:5
  });
  assert.equal(p.aggregateVotes([{totalVotes:1,o0:2}],poll.options),null);
  assert.equal(p.aggregateVotes([{totalVotes:-1}],poll.options),null);
  assert.equal(p.aggregateVotes(Array(33).fill({totalVotes:0}),poll.options),null);
  assert.deepEqual(p.aggregateVotes([],poll.options),{voteCounts:{Yes:0,No:0,Maybe:0},totalVotes:0});
});
test("publisher input has strict fields and time bounds",()=>{
  const input={question:poll.question,options:poll.options,audienceType:"taluka",audienceValue:"Bhuj",
    startAtMs:NOW,endAtMs:NOW+60000,anonymous:true,showResultsBeforeClose:false};
  assert.equal(p.validPollCreation(input,NOW)?.published,true);
  assert.equal(p.validPollCreation({...input,option:"Yes"},NOW),null);
  assert.equal(p.validPollCreation({...input,endAtMs:NOW-1},NOW),null);
  assert.equal(p.validPollCreation({...input,audienceValue:""},NOW),null);
  assert.equal(p.validPollCreation({...input,options:["yes","yes"]},NOW),null);
  assert.equal(p.validPollCreation({...input,question:""},NOW),null);
});
test("only scoped and explicitly authorized publishers can manage",()=>{
  const scope={status:"active",canManagePolls:true,allowedAudienceTypes:["taluka"],taluka:"Bhuj"};
  assert.equal(p.authorizedPollPublisher(scope,poll),true);
  assert.equal(p.authorizedPollPublisher({...scope,status:"disabled"},poll),false);
  assert.equal(p.authorizedPollPublisher({...scope,taluka:"Mandvi"},poll),false);
  assert.equal(p.authorizedPollPublisher(scope,{...poll,audienceType:"everyone",audienceValue:""}),false);
  assert.equal(p.authorizedPollPublisher({...scope,allowedAudienceTypes:["everyone"],districtWide:true},{...poll,audienceType:"everyone",audienceValue:""}),true);
});
test("per-user budget closes after 60 operations in a time window",()=>{
  let state;
  for(let i=0;i<60;i++)state=p.budgetDecision(state,NOW+i);
  assert.equal(state.count,60);
  assert.equal(p.budgetDecision(state,NOW+61),null);
  assert.equal(p.budgetDecision(state,NOW+15*60*1000).count,1);
});
test("polls are hard-disabled on the live Firebase project",()=>{
  assert.equal(p.pollStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
    KMC_POLLS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45",KMC_ENABLE_POLLS_V2:"true"}),false);
  assert.equal(p.pollStagingAllowed({GCLOUD_PROJECT:"kmc-isolated-staging",
    KMC_POLLS_STAGING_PROJECT_ID:"kmc-isolated-staging",KMC_ENABLE_POLLS_V2:"true"}),true);
  assert.equal(p.pollStagingAllowed({GCLOUD_PROJECT:"kmc-isolated-staging",
    KMC_POLLS_STAGING_PROJECT_ID:"kmc-isolated-staging",KMC_ENABLE_POLLS_V2:"false"}),false);
});
test("corrupt negative request budgets cannot lead to unlimited access",()=>{
  assert.deepEqual(p.budgetDecision({count:-20,windowStartMs:NOW},NOW+100),{
    count:1,windowStartMs:NOW+100
  });
});
