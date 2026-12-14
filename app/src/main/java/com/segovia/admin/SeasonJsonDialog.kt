package com.segovia.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONObject

private data class SeasonEpisode(var title: String = "", var synopsis: String = "", var age: String = "", var duration: String = "", var date: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonJsonDialog(defaultSeries: String, onDismiss: () -> Unit, onExport: (String, String) -> Unit) {
    var series by remember { mutableStateOf(defaultSeries) }
    var season by remember { mutableStateOf("1") }
    val episodes = remember { mutableStateListOf(SeasonEpisode()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear JSON de temporada") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Cargá todos los capítulos. Se conserva el formato JSON de Segovia TV.")
                OutlinedTextField(series, { series = it }, label = { Text("Nombre de la serie") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(season, { season = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Temporada") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                episodes.forEachIndexed { i, ep ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text("Episodio " + (i + 1), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (episodes.size > 1) TextButton(onClick = { episodes.removeAt(i) }) { Text("Quitar") }
                            }
                            OutlinedTextField(ep.title, { ep.title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(ep.synopsis, { ep.synopsis = it }, label = { Text("Sinopsis") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                            OutlinedTextField(ep.age, { ep.age = it }, label = { Text("Edad (18+)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(ep.duration, { ep.duration = it }, label = { Text("Duración (55 min)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(ep.date, { ep.date = it }, label = { Text("Fecha (18 dic 2021)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        }
                    }
                }
                OutlinedButton(onClick = { episodes.add(SeasonEpisode()) }, modifier = Modifier.fillMaxWidth()) { Text("Agregar episodio") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val safe = series.trim().replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-')
                val number = (season.toIntOrNull() ?: 1).coerceAtLeast(1)
                if (safe.isNotBlank() && episodes.isNotEmpty()) {
                    val root = JSONObject()
                    episodes.forEachIndexed { i, ep ->
                        root.put((i + 1).toString(), JSONObject().apply {
                            put("titulo", ep.title); put("sinopsis", ep.synopsis); put("edad", ep.age)
                            put("duracion", ep.duration); put("fecha", ep.date)
                        })
                    }
                    onExport(safe + "-S" + number.toString().padStart(2, '0') + ".json", root.toString(2))
                }
            }) { Text("Generar JSON") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
