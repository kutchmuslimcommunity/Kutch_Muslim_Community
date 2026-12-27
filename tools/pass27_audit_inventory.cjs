"use strict";
// Source inventory only: never treat regex counts as interactive-device tests.
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
function walk(folder, filter){
  const dir=path.join(root,folder);
  if(!fs.existsSync(dir))return [];
  const files=[];
  function visit(abs){
    for(const entry of fs.readdirSync(abs,{withFileTypes:true})){
      if(["node_modules","build",".gradle",".git"].includes(entry.name))continue;
      const next=path.join(abs,entry.name);
      if(entry.isDirectory())visit(next);
      else if(filter(next))files.push(path.relative(root,next).replaceAll(path.sep,"/"));
    }
  }
  visit(dir);
  return files.sort();
}
const features=walk("app/src/main/java/com/kutchmuslim/enterprise/features",p=>p.endsWith(".kt"));
const allAndroid=walk("app/src/main",p=>p.endsWith(".kt"));
const server=walk("functions",p=>p.endsWith(".js")&&!p.endsWith(".test.js"));
const backendTests=walk("functions",p=>p.endsWith(".test.js"));
const all=features.map(file=>({file,text:fs.readFileSync(path.join(root,file),"utf8")}));
const testRegex=(text,pattern)=>[...text.matchAll(pattern)].length;
const groups={};
for(const {file,text} of all){
  const group=file.split("/features/")[1].split("/")[0];
  const row=groups[group]??={kotlinFiles:0,buttonSyntax:0,inputSyntax:0,onClickSyntax:0,emptyClickCallbacks:0,todos:0};
  row.kotlinFiles++;
  row.buttonSyntax+=testRegex(text,/\b(?:Button|OutlinedButton|TextButton|IconButton|FloatingActionButton)\s*\(/g);
  row.inputSyntax+=testRegex(text,/\b(?:TextField|OutlinedTextField|EntryField|BilingualEntryUi|SelectEntry)\s*\(/g);
  row.onClickSyntax+=testRegex(text,/\bonClick\s*=/g);
  row.emptyClickCallbacks+=testRegex(text,/\bonClick\s*=\s*\{\s*\}/g);
  row.todos+=testRegex(text,/\b(?:TODO\s*\(|NotImplementedError\s*\()/g);
}
const callingModules=server.filter(file=>/\bonCall\s*\(/.test(fs.readFileSync(path.join(root,file),"utf8")));
const noLocalAppCheck=callingModules.filter(file=>!fs.readFileSync(path.join(root,file),"utf8").includes("enforceAppCheck"));
const counts={featureKotlin:features.length,allAppKotlin:allAndroid.length,backendJavascript:server.length,
 backendTestFiles:backendTests.length,callableModules:callingModules.length,
 uiButtons:Object.values(groups).reduce((t,x)=>t+x.buttonSyntax,0),
 uiInputs:Object.values(groups).reduce((t,x)=>t+x.inputSyntax,0),
 uiClickBindings:Object.values(groups).reduce((t,x)=>t+x.onClickSyntax,0),
 noOpClickBindings:Object.values(groups).reduce((t,x)=>t+x.emptyClickCallbacks,0),
 TODOs:Object.values(groups).reduce((t,x)=>t+x.todos,0)};
const output={date:"2026-11-15",baseline:"Pass 26 source ZIP",scope:"static code inventory only",
 counts,featureGroups:groups,
 flags:{callableModulesWithoutLocalAppCheckString:noLocalAppCheck,
   note:"Functions may reference shared options; manual review required for all flagged modules. Empty handlers may be in previews."},
 verification:{fullAndroidBuild:"NOT COMPILED",firebaseEmulator:"NOT RUN",realDevice:"NOT TESTED"}};
if(require.main===module)process.stdout.write(JSON.stringify(output,null,2)+"\n");
module.exports={run:()=>output};
