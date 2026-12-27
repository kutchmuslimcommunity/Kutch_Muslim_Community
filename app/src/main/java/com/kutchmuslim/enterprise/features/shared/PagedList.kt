package com.kutchmuslim.enterprise.features.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun PublicList(
    records:List<PublicRecord>,loading:Boolean,more:Boolean,error:String?,
    refresh:()->Unit,load:()->Unit,
    content:@Composable (PublicRecord)->Unit
) {
    LazyColumn(modifier=Modifier.fillMaxSize(),
        contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {Row {
            TextButton(onClick=refresh) {Text("↻ Refresh / રિફ્રેશ",color=KmcBlue)}
        }}
        if(error!=null) item { PageNotice(error,refresh) }
        if(records.isEmpty()&&!loading&&error==null) item {
            PageNotice(if(more)"No matches in the loaded page. Load more. / વધુ પરિણામ માટે વધુ લોડ કરો." else "No published records available / હાલમાં કોઈ માહિતી ઉપલબ્ધ નથી")
        }
        items(records,key={it.id}) {content(it)}
        if(loading) item {LinearProgressIndicator(Modifier.fillMaxWidth(),color=KmcBlue)}
        if(more && !loading) item {
            OutlinedButton(onClick=load,modifier=Modifier.fillMaxWidth()) {
                Text("Load more / વધુ જુઓ",color=KmcBlue)
            }
        }
    }
}
