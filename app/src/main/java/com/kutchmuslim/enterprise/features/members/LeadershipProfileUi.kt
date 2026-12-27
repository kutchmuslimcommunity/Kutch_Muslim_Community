package com.kutchmuslim.enterprise.features.members

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog
import com.kutchmuslim.enterprise.features.shared.*

// Renders only the authorized directory projection; no independent private census fetch.
@Composable
internal fun LeadershipProfileUi(p: LeadershipMember, scope: LeadershipScope) {
    val gu=isGujarati()
    val lang=if(gu) "gu" else "en"
    Column(Modifier.fillMaxSize().directoryBenchmarkTag("kmc_member_profile_page").verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Panel {
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(112.dp).clip(CircleShape),contentAlignment=Alignment.Center) { LeadershipPortrait(p,scope) }
                Text(label(gu,p),Modifier.directoryBenchmarkTag("kmc_member_detail"),style=MaterialTheme.typography.titleLarge,color=KmcInk)
                Text(post(gu,p.role),color=KmcBlue,style=MaterialTheme.typography.titleMedium)
                if(p.selfDeclared) Text(bilingual(gu,"Self-declared position","સ્વઘોષિત હોદ્દો"),color=KmcMuted,style=MaterialTheme.typography.labelMedium)
            }
        }
        Panel {
            Heading(bilingual(gu,"Leadership details","આગેવાનીની વિગતો"))
            Detail(bilingual(gu,"Post","હોદ્દો"),post(gu,p.role))
            Detail(bilingual(gu,"Age","ઉંમર"),p.age?.toString()?:"—")
            Detail(bilingual(gu,"Organization","સંસ્થા"),if(p.samaj=="Akhil Kutch Muslim Samaj") bilingual(gu,p.samaj,"અખિલ કચ્છ મુસ્લિમ સમાજ") else RegistrationDisplayCatalog.label("samaj",p.samaj,lang))
            Detail(bilingual(gu,"Leadership level","આગેવાનીનું સ્તર"),leadershipLevels.firstOrNull { it.id==scope.level }?.label(lang).orEmpty())
            Detail(bilingual(gu,"District","જિલ્લો"),bilingual(gu,"Kutch","કચ્છ"))
            if(p.taluka.isNotBlank()) Detail(bilingual(gu,"Taluka","તાલુકો"),RegistrationDisplayCatalog.label("taluka",p.taluka,lang))
            if(p.cityVillage.isNotBlank()) Detail(bilingual(gu,"City / Village","શહેર / ગામ"),RegistrationDisplayCatalog.label("cityVillage",p.cityVillage,lang,p.taluka))
        }
    }
}
