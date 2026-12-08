package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

@Composable
fun NavigationPositionSettings(top: Boolean,onChange: (Boolean)->Boolean) {
    var error by remember {mutableStateOf(false)}
    DesignCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp)) {
            Text(tr("موضع أزرار التنقل", "Navigation position"),style=MaterialTheme.typography.titleMedium)
            listOf(true to tr("أعلى الشاشة", "Top of screen"),false to tr("أسفل الشاشة", "Bottom of screen")).forEach {(value,label)->
                Row(verticalAlignment=Alignment.CenterVertically) {
                    RadioButton(selected=top==value,onClick={error=!onChange(value)})
                    TextButton(onClick={error=!onChange(value)}) {Text(label)}
                }
            }
            if(error)Text(tr("تعذر حفظ الاختيار", "Could not save your choice"),color=MaterialTheme.colorScheme.error)
        }
    }
}
