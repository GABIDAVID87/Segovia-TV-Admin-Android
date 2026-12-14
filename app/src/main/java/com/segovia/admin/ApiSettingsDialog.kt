package com.segovia.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ApiSettingsDialog(prefs: android.content.SharedPreferences, onDismiss: () -> Unit) {
    var tmdb by remember { mutableStateOf(prefs.getString("tmdb_key", "").orEmpty()) }
    var tvdb by remember { mutableStateOf(prefs.getString("tvdb_key", "").orEmpty()) }
    var fanart by remember { mutableStateOf(prefs.getString("fanart_key", "").orEmpty()) }
    var showTmdb by remember { mutableStateOf(false) }
    var showTvdb by remember { mutableStateOf(false) }
    var showFanart by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuración de APIs", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Conectá tus fuentes para buscar sinopsis, episodios, pósters y banners.", color = Color(0xFFB9B1CC))
                ApiKeyField("TMDB", "API Key v3", tmdb, { tmdb = it }, showTmdb, { showTmdb = it }, "Películas, series, sinopsis, pósters y fondos.")
                ApiKeyField("TheTVDB", "API Key", tvdb, { tvdb = it }, showTvdb, { showTvdb = it }, "Series, temporadas y sinopsis de capítulos.")
                ApiKeyField("Fanart.tv", "Client API Key", fanart, { fanart = it }, showFanart, { showFanart = it }, "Pósters, logos y banners adicionales.")
                Text("Las claves se guardan en este dispositivo. No las publiques en GitHub ni las compartas.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFCC80))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit().putString("tmdb_key", tmdb.trim()).putString("tvdb_key", tvdb.trim()).putString("fanart_key", fanart.trim()).apply()
                onDismiss()
            }) { Text("Guardar APIs") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = Color(0xFF241D38),
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}

@Composable
private fun ApiKeyField(title: String, label: String, value: String, onValue: (String) -> Unit, visible: Boolean, onVisible: (Boolean) -> Unit, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.Bold, color = Color(0xFF9B7BFF))
        Text(description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9B1CC))
        OutlinedTextField(
            value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth(),
            label = { Text(label) }, singleLine = true,
            visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
            trailingIcon = { TextButton(onClick = { onVisible(!visible) }) { Text(if (visible) "Ocultar" else "Ver") } }
        )
    }
}
