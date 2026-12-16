package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelPickerModelList(models: List<String>, selected: String, onSelect: (String) -> Unit) {
    val colors = LocalFccColors.current
    Spacer(Modifier.height(8.dp))
    LazyColumn(Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(models, key = { it }) { ref ->
            val active = selected == ref
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (active) colors.accentMuted else Color.Transparent)
                    .clickable { onSelect(ref) }.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = active, onClick = { onSelect(ref) })
                Spacer(Modifier.width(6.dp))
                ModelPickerModelLabel(ref, active, Modifier.weight(1f))
                if (active) Icon(Icons.Default.Check, contentDescription = "Selecionado", tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}
