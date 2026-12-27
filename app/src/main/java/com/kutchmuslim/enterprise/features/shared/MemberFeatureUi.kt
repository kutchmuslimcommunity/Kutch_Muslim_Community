package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

internal val KmcBlue = Color(0xFF3F51B5)
internal val KmcInk = Color(0xFF17223B)
internal val KmcMuted = Color(0xFF44516B)
internal val KmcBorder = Color(0xFFDDE3F2)
internal val KmcBg = Color(0xFFF2F6FF)
internal val KmcWhite = Color.White

@Composable
internal fun isGujarati() = LocalKmcLanguage.current == "gu"
internal fun bilingual(gu:Boolean,en:String,guText:String) = asciiDisplayDigits(if(gu) guText else en)

@Composable
internal fun MemberScreen(
    titleEn:String, titleGu:String,
    onBack:()->Unit, onHome:()->Unit,
    actions: @Composable RowScope.()->Unit = {},
    content: @Composable ColumnScope.()->Unit
) {
    val gu=isGujarati()
    Column(Modifier.fillMaxSize().background(KmcBg)) {
        Row(
            Modifier.fillMaxWidth().height(55.dp).background(
                Brush.horizontalGradient(listOf(Color(0xFF273F9E),KmcBlue))
            ), verticalAlignment=Alignment.CenterVertically
        ) {
            IconButton(onClick=onBack) {
                Icon(painterResource(R.drawable.ic_kmc_back), "Back", tint=KmcWhite)
            }
            Text(bilingual(gu,titleEn,titleGu), Modifier.weight(1f),
                color=KmcWhite,fontWeight=FontWeight.Bold,fontSize=16.sp,
                textAlign=TextAlign.Center,maxLines=1)
            actions()
            IconButton(onClick=onHome) {
                Icon(painterResource(R.drawable.ic_kmc_home), "Home", tint=KmcWhite)
            }
        }
        Column(Modifier.fillMaxSize(), content=content)
    }
}

@Composable
internal fun Panel(
    modifier:Modifier=Modifier,
    content: @Composable ColumnScope.()->Unit
) {
    Surface(
        modifier=modifier.fillMaxWidth(),color=KmcWhite,
        shape=RoundedCornerShape(15.dp),
        border=BorderStroke(1.dp,KmcBorder)
    ) {
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

@Composable internal fun Heading(text:String, modifier: Modifier = Modifier) {
    Text(text,modifier=modifier,color=KmcBlue,fontWeight=FontWeight.Bold,fontSize=15.sp)
}
@Composable internal fun Detail(label:String,value:String) {
    if(value.isNotBlank()) Row(Modifier.fillMaxWidth()) {
        Text(asciiDisplayDigits(label),color=KmcMuted,fontSize=12.sp,modifier=Modifier.weight(1f))
        Text(asciiDisplayDigits(value),color=KmcInk,fontSize=13.sp,fontWeight=FontWeight.Medium,
            modifier=Modifier.weight(1.4f))
    }
}
@Composable internal fun PageNotice(message:String,onRetry:(()->Unit)?=null) {
    Panel {
        Text(message,color=KmcMuted,fontSize=13.sp)
        if(onRetry!=null) TextButton(onClick=onRetry) { Text("↻ Retry / ફરી પ્રયાસ કરો",color=KmcBlue) }
    }
}
@Composable internal fun ActionButton(text:String,onClick:()->Unit,enabled:Boolean=true) {
    Button(onClick=onClick,enabled=enabled,colors=ButtonDefaults.buttonColors(containerColor=KmcBlue),
        modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(12.dp)) { Text(text,color=KmcWhite) }
}
@Composable internal fun EntryField(
    label:String,value:String,onChange:(String)->Unit,
    max:Int=240,multiline:Boolean=false,number:Boolean=false,benchmarkTag:String?=null
) {
    OutlinedTextField(
        value=value,onValueChange={onChange((if(number) it.filter(Char::isDigit) else it).take(max))},
        modifier=Modifier.fillMaxWidth().directoryBenchmarkTag(benchmarkTag),label={Text(label,color=KmcInk)},
        minLines=if(multiline)3 else 1,maxLines=if(multiline)6 else 1,
        singleLine=!multiline,
        shape=RoundedCornerShape(12.dp),
        colors=OutlinedTextFieldDefaults.colors(
            focusedTextColor=KmcInk,unfocusedTextColor=KmcInk,
            focusedLabelColor=KmcInk,unfocusedLabelColor=KmcInk,
            focusedBorderColor=KmcBlue,unfocusedBorderColor=KmcBorder,
            focusedContainerColor=KmcWhite,unfocusedContainerColor=KmcWhite
        )
    )
}
@Composable internal fun SelectEntry(
    label:String,selected:String,choices:List<String>,onPick:(String)->Unit
) = TaggedSelectEntry(label, selected, choices, null, onPick)

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun TaggedSelectEntry(
    label:String,selected:String,choices:List<String>,benchmarkTag:String?,onPick:(String)->Unit
) {
    val gu=isGujarati()
    fun labelFor(value:String):String {
        if(value.isBlank())return bilingual(gu,"All","બધા")
        val field = when(label) {
            "Education", "શિક્ષણ" -> "education"
            "Marital Status", "Marital status", "વૈવાહિક સ્થિતિ" -> "maritalStatus"
            else -> ""
        }
        if (field.isNotBlank()) return com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog.label(field, value, if(gu) "gu" else "en")
        val options=RegistrationCatalog.taluka+RegistrationCatalog.samaj+RegistrationCatalog.gender
        val option=options.firstOrNull {it.id==value}
        if(option!=null)return option.label(if(gu)"gu" else "en")
        if(!gu)return mapOf(
            "all" to "All", "master" to "Master Admin", "admin" to "Admin",
            "subadmin" to "Sub-admin", "community" to "Community",
            "samaj" to "Samaj", "taluka" to "Taluka", "village" to "Village"
        )[value] ?: value
        return mapOf("all" to "બધા", "master" to "માસ્ટર એડમિન",
            "admin" to "એડમિન", "subadmin" to "સબ-એડમિન",
            "community" to "સમગ્ર સમુદાય", "samaj" to "સમાજ",
            "taluka" to "તાલુકો", "village" to "ગામ", "Any" to "કોઈપણ","Full-time" to "પૂર્ણ સમય","Part-time" to "અંશ સમય","Contract" to "કરાર","Internship" to "ઇન્ટર્નશિપ","Complaint" to "ફરિયાદ","App problem" to "એપની સમસ્યા","Suggestion" to "સૂચન","Complaint against an admin" to "વ્યવસ્થાપક સામે ફરિયાદ")[value] ?: value
    }
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}) {
        OutlinedTextField(value=labelFor(selected),onValueChange={},readOnly=true,singleLine=true,
            modifier=Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).directoryBenchmarkTag(benchmarkTag),
            label={Text(label,color=KmcInk)},
            trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)},
            shape=RoundedCornerShape(12.dp),
            colors=OutlinedTextFieldDefaults.colors(
                focusedTextColor=KmcInk,unfocusedTextColor=KmcInk,
                focusedLabelColor=KmcInk,unfocusedLabelColor=KmcInk,
                focusedBorderColor=KmcBlue,unfocusedBorderColor=KmcBorder,
                focusedContainerColor=KmcWhite,unfocusedContainerColor=KmcWhite
            )
        )
        ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false},containerColor=KmcWhite,
            modifier=Modifier.heightIn(max=325.dp),shape=RoundedCornerShape(12.dp)) {
            choices.forEachIndexed { index, choice ->
                DropdownMenuItem(text={Text(labelFor(choice),color=KmcInk)},onClick={expanded=false;onPick(choice)},
                    modifier=Modifier.background(if(choice==selected)Color(0xFFEAF0FF) else KmcWhite)
                        .directoryBenchmarkTag(benchmarkTag?.let { "${it}_option_$index" }))
            }
        }
    }
}
@Composable internal fun PhoneDial(number:String,label:String="📞 Call") {
    val context=LocalContext.current
    val clean=number.filter {it.isDigit()||it=='+'}
    if(clean.count(Char::isDigit) in 3..15) OutlinedButton(onClick={
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
    }) {Text("$label · $number",color=KmcBlue)}
}
@Composable internal fun Tabs(
    labels:List<String>,selected:Int,onChange:(Int)->Unit
) {
    ScrollableTabRow(selectedTabIndex=selected,containerColor=KmcWhite,
        edgePadding=0.dp,contentColor=KmcBlue) {
        labels.forEachIndexed { index,title ->
            Tab(selected=selected==index,onClick={onChange(index)},text={
                Text(title, color=if(selected==index)KmcBlue else KmcMuted,
                    fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            })
        }
    }
}
