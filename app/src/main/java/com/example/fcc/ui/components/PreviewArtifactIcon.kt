package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FccArtifactIndigoBg
import com.example.ui.theme.FccArtifactIndigoTint

@Composable
internal fun PreviewArtifactIcon() {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(FccArtifactIndigoBg), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Layers, null, tint = FccArtifactIndigoTint, modifier = Modifier.size(22.dp))
    }
}
