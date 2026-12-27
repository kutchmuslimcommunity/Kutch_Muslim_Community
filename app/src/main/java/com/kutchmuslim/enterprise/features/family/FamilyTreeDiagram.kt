package com.kutchmuslim.enterprise.features.family

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

@Composable internal fun FamilyTreeDiagram(graph:FamilyGraph,root:String,gu:Boolean,onSelect:(String)->Unit) {
    val groups=graph.relatives(root)
    val seen=mutableSetOf<String>()
    val levels=listOf(groups["Grandparents"].orEmpty(),groups["Parents"].orEmpty(),
        groups["Siblings"].orEmpty()+groups["Self"].orEmpty()+groups["Spouses"].orEmpty(),
        groups["Children"].orEmpty(),groups["Grandchildren"].orEmpty())
        .map {people->people.filter {seen.add(it.id)}}
    var zoom by remember(root){mutableFloatStateOf(0.65f)}
    var pan by remember(root){mutableStateOf(Offset.Zero)}
    val positions=remember(root,graph){buildMap<String,Offset> {
        levels.forEachIndexed {row,people->people.forEachIndexed {index,person->
            put(person.id,Offset((index-(people.size-1)/2f)*200f,row*115f))
        }}
    }}
    Panel {
        Heading(bilingual(gu,"Family connections","પરિવારના સંબંધો"))
        Text(bilingual(gu,"Pinch to zoom, drag to move; tap a member to explore.","મોટું કરવા પિંચ કરો, ખસેડવા ખેંચો; સભ્યનો પરિવાર જોવા ટૅપ કરો."),color=KmcMuted)
        Canvas(Modifier.fillMaxWidth().height(350.dp)
            .pointerInput(root,graph){detectTransformGestures {_,move,scale,_->pan+=move;zoom=(zoom*scale).coerceIn(0.2f,2.5f)}}
            .pointerInput(root,graph,zoom,pan){detectTapGestures {tap->
                val origin=Offset(size.width/2f,25f)+pan
                val point=(tap-origin)/zoom
                positions.entries.firstOrNull {(_,p)->point.x in p.x-85..p.x+85 && point.y in p.y..p.y+70}?.key?.let {id->
                    if(graph.people[id]?.registered==true)onSelect(id)
                }
            }}) {
            val origin=Offset(size.width/2f,25f)+pan
            withTransform({translate(origin.x,origin.y);scale(zoom,zoom,pivot=Offset.Zero)}) {
                positions.forEach {(id,p)->
                    val person=graph.people[id] ?: return@forEach
                    person.parents.filterNot { it in person.derivedParents }.forEach {parent->positions[parent]?.let {q->drawLine(Color(0xFF343A46),Offset(q.x,q.y+70),p,strokeWidth=2f)}}
                    person.spouses.filter {id<it}.forEach {spouse->positions[spouse]?.let {q->drawLine(Color(0xFF9C4473),Offset(p.x,p.y+35),Offset(q.x,q.y+35),strokeWidth=3f)}}
                }
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {textAlign=Paint.Align.CENTER;textSize=17f;color=android.graphics.Color.rgb(23,34,59)}
                positions.forEach {(id,p)->
                    val person=graph.people[id] ?: return@forEach
                    drawRoundRect(if(id==root)Color(0xFFCEDAFF) else if(person.registered)Color(0xFFE3F3E9) else Color(0xFFFFEAC7),
                        Offset(p.x-85,p.y),Size(170f,70f),androidx.compose.ui.geometry.CornerRadius(10f,10f))
                    drawContext.canvas.nativeCanvas.drawText(person.displayName(gu).ifBlank {bilingual(gu,"Relative","સંબંધી")}.take(20),p.x,p.y+28,paint)
                    // Only the member's name and surname belong on the node.
                }
            }
        }
        TextButton(onClick={zoom=0.65f;pan=Offset.Zero}){Text(bilingual(gu,"Reset view","દૃશ્ય રીસેટ કરો"))}
    }
}
