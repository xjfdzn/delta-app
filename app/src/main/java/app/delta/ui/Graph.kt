package app.delta.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.delta.AppGraph
import app.delta.DeltaApplication

@Composable
fun graph(): AppGraph = (LocalContext.current.applicationContext as DeltaApplication).graph
