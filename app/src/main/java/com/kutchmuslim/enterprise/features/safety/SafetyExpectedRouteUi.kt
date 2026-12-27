package com.kutchmuslim.enterprise.features.safety

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** User-drawn route only: no automatic inference of a destination or safety threat. */
@Composable
internal fun SafetyExpectedRouteUi(
    gu: Boolean, accountKey: String, session: SafetyLocationRepository.Session,
    busy: Boolean,
    onSave: (List<SafetyLocationRepository.Position>?, Int) -> Unit
) {
    var editing by remember(accountKey,session.id) { mutableStateOf(false) }
    var points by remember(accountKey,session.id) {
        mutableStateOf(session.expectedRoute?.waypoints.orEmpty())
    }
    var radius by remember(accountKey,session.id) {
        mutableIntStateOf(session.expectedRoute?.corridorMeters ?: 250)
    }
    Panel {
        Heading(bilingual(gu,"Expected route and deviation alerts",
            "અપેક્ષિત માર્ગ અને ફેરફારની ચેતવણી"))
        Text(bilingual(gu,
            "Route warnings work only after you draw your planned path. A route corridor is approximate and is not road navigation. Two reliable out-of-corridor samples are required.",
            "તમે નકશામાં આયોજિત માર્ગ દોરો ત્યાર પછી જ માર્ગની ચેતવણી મળશે. માર્ગની સીમા અંદાજિત છે, તે નેવિગેશન નથી. બે વિશ્વસનીય GPS નોંધ જરૂરી છે."),
            color=KmcMuted)
        if (session.expectedRoute!=null) Text(bilingual(gu,"Route configured","માર્ગ સેટ થયો છે")+
            " · ${session.expectedRoute.corridorMeters} m")
        OutlinedButton(enabled=!busy,onClick={editing=!editing}) {
            Text(bilingual(gu,"Draw/edit expected route","અપેક્ષિત માર્ગ દોરો/સુધારો"))
        }
        if (editing) {
            Text(bilingual(gu,"Tap the map in travel order (2–12 waypoints).",
                "મુસાફરીના ક્રમ પ્રમાણે નકશા પર 2–12 સ્થાન પસંદ કરો."))
            SafetyFamilyMapUi(gu,
                markers=points.mapIndexed { i,point -> FamilyMapMarker("route_$i","${i+1}",point) },
                route=points,
                onPick={point->if(points.size<12) points=points+point},
                modifier=Modifier.fillMaxWidth().height(240.dp))
            Text("${points.size}/12")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(enabled=points.isNotEmpty(),onClick={points=points.dropLast(1)}) {
                    Text(bilingual(gu,"Undo point","પાછળનું સ્થાન કાઢો")) }
                TextButton(enabled=points.isNotEmpty(),onClick={points=emptyList()}) {
                    Text(bilingual(gu,"Clear drawing","રેખા સાફ કરો")) }
            }
            Text(bilingual(gu,"Deviation corridor width","માર્ગની સીમાનું અંતર"))
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                listOf(100,150,250,500,1000).forEach { value ->
                    FilterChip(selected=radius==value,onClick={radius=value},
                        label={Text("${value}m")})
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!busy && points.size>=2,
                    onClick={onSave(points,radius);editing=false}) {
                    Text(bilingual(gu,"Save route","માર્ગ સાચવો"))
                }
                TextButton(enabled=!busy,onClick={onSave(null,radius);points=emptyList();editing=false}) {
                    Text(bilingual(gu,"Disable route alerts","માર્ગ ચેતવણી બંધ કરો"))
                }
            }
        }
    }
}
