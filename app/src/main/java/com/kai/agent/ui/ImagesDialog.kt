package com.kai.agent.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun ImagesDialog(state:KaiUiState,actions:KaiUiActions,onClose:()->Unit) {
    val image=state.image
    var prompt by remember(image.pending,image.prompt) {mutableStateOf(image.prompt)}
    var clearing by remember {mutableStateOf(false)}
    var saveStatus by remember {mutableStateOf("")}
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,image.generated?.base64) {
        value=withContext(Dispatchers.Default) {runCatching {image.generated?.base64?.let {val bytes=java.util.Base64.getDecoder().decode(it);BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.asImageBitmap()}}.getOrNull()}
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) {uri->
        val b64=image.generated?.base64
        if(uri!=null && b64!=null)scope.launch {saveStatus=runCatching {withContext(Dispatchers.IO) {context.contentResolver.openOutputStream(uri)?.use {it.write(java.util.Base64.getDecoder().decode(b64))} ?: error("Unable to open destination")};"Image saved."}.getOrElse {"Could not save this image. Try another destination."}}
    }
    Dialog(onDismissRequest={if(!image.busy)onClose()}) {
        Surface(shape=MaterialTheme.shapes.large) {Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Create an image",style=MaterialTheme.typography.titleLarge)
            Text("FLUX.2 klein 4B · 1024 × 1024\n17.5 credits per image",style=MaterialTheme.typography.bodyMedium)
            Text(if(state.account.freeOnly) "Uses your free allowance. Enable Use purchased credits in Account for paid fallback." else "Free credits first, then purchased credits.",style=MaterialTheme.typography.bodySmall)
            if(image.error.isNotBlank())Text(image.error,color=MaterialTheme.colorScheme.error)
            bitmap?.let {Image(it,image.generated?.prompt,Modifier.fillMaxWidth().aspectRatio(1f));TextButton(onClick={save.launch("kai-${image.generated?.id}.png")}) {Text("Save image")}}
            if(saveStatus.isNotBlank())Text(saveStatus)
            OutlinedTextField(value=prompt,onValueChange={prompt=it.take(4000)},label={Text("Describe your image")},minLines=3,enabled=!image.busy&&!image.pending,modifier=Modifier.fillMaxWidth())
            Button(onClick={actions.generateImage(prompt)},enabled=!image.busy&&(prompt.isNotBlank()||image.pending)) {if(image.busy){CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp);Spacer(Modifier.width(8.dp))};Text(if(image.pending) "Recover saved image" else "Generate image")}
            if(image.pending&&!image.busy)TextButton(onClick={clearing=true}) {Text("New image request")}
            TextButton(onClick=onClose,enabled=!image.busy) {Text("Close")}
        }}
    }
    if(clearing)AlertDialog(onDismissRequest={clearing=false},title={Text("Clear saved request?")},text={Text("Recover it first if the connection was interrupted. Starting another request can generate another billable image.")},confirmButton={TextButton(onClick={actions.clearImageRequest();clearing=false}) {Text("Clear request")}},dismissButton={TextButton(onClick={clearing=false}) {Text("Keep request")}})
}
