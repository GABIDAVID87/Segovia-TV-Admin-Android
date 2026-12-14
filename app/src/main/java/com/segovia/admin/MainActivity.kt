package com.segovia.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private val Ink = Color(0xFF171326)
private val Panel = Color(0xFF241D38)
private val Purple = Color(0xFF9B7BFF)
private val Muted = Color(0xFFB9B1CC)

data class MediaItem(
    val id: String,
    val title: String,
    val category: String,
    val year: String,
    val poster: String,
    val banner: String,
    val synopsis: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(23, 19, 38)
        window.navigationBarColor = android.graphics.Color.rgb(23, 19, 38)
        setContent { SegoviaAdminApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegoviaAdminApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("segovia_admin", 0) }
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MediaItem?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var showSeasonJson by remember { mutableStateOf(false) }
    var showMetadataBrowser by remember { mutableStateOf(false) }
    var showApiSettings by remember { mutableStateOf(false) }
    var pendingSeasonJson by remember { mutableStateOf<String?>(null) }
    val exportSeasonJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingSeasonJson
        if (uri != null && json != null) runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) } }
        pendingSeasonJson = null
    }
    val allItems = remember(refresh) {
        val arr = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrDefault(JSONArray())
        (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                MediaItem(o.optString("id"), o.optString("title"), o.optString("category"),
                    o.optString("year"), o.optString("poster"), o.optString("banner"), o.optString("synopsis"))
            }.getOrNull()
        }
    }
    val visible = allItems.filter {
        query.isBlank() || it.title.contains(query, true)
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Purple, background = Ink, surface = Panel,
        onBackground = Color.White, onSurface = Color.White,
        secondary = Muted
    )) {
        Scaffold(
            containerColor = Ink,
            topBar = {
                Column(Modifier.fillMaxWidth().background(Ink).padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("SEGOVIA TV", color = Purple, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("Centro de contenido", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Default.Settings, contentDescription = "Configuración de APIs", tint = Muted, modifier = Modifier.clickable { showApiSettings = true }.padding(8.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Buscar película o serie…", color = Muted) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) showMetadataBrowser = true }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Purple, unfocusedBorderColor = Panel,
                            focusedContainerColor = Panel, unfocusedContainerColor = Panel
                        )
                    )
                }
            },
        ) { _ ->
            Spacer(Modifier.fillMaxSize())
        }

        if (showApiSettings) ApiSettingsDialog(prefs = prefs, onDismiss = { showApiSettings = false })

        if (showEditor) {
            MediaEditorDialog(
                initial = editing,
                category = editing?.category ?: "Películas",
                onDismiss = { showEditor = false },
                onSave = { item ->
                    val updated = allItems.filterNot { it.id == item.id }.toMutableList().apply { add(item) }
                    val arr = JSONArray()
                    updated.forEach { m ->
                        arr.put(JSONObject().apply {
                            put("id", m.id); put("title", m.title); put("category", m.category)
                            put("year", m.year); put("poster", m.poster); put("banner", m.banner); put("synopsis", m.synopsis)
                        })
                    }
                    prefs.edit().putString("items", arr.toString()).apply()
                    refresh++
                    showEditor = false
                }
            )
        }
        if (showMetadataBrowser) MetadataBrowserDialog(
            query = query.trim(),
            prefs = prefs,
            onDismiss = { showMetadataBrowser = false },
            onUseSynopsis = { value ->
                val item = allItems.firstOrNull { it.title.equals(query.trim(), true) }
                if (item != null) {
                    val arr = JSONArray()
                    allItems.map { if (it.id == item.id) it.copy(synopsis = value) else it }.forEach { m ->
                        arr.put(JSONObject().apply { put("id",m.id);put("title",m.title);put("category",m.category);put("year",m.year);put("poster",m.poster);put("banner",m.banner);put("synopsis",m.synopsis) })
                    }
                    prefs.edit().putString("items",arr.toString()).apply();refresh++
                }
            },
            onUsePoster = { value ->
                val item = allItems.firstOrNull { it.title.equals(query.trim(), true) }
                if (item != null) {
                    val arr = JSONArray()
                    allItems.map { if (it.id == item.id) it.copy(poster = value) else it }.forEach { m ->
                        arr.put(JSONObject().apply { put("id",m.id);put("title",m.title);put("category",m.category);put("year",m.year);put("poster",m.poster);put("banner",m.banner);put("synopsis",m.synopsis) })
                    }
                    prefs.edit().putString("items",arr.toString()).apply();refresh++
                }
            },
            onUseBanner = { value ->
                val item = allItems.firstOrNull { it.title.equals(query.trim(), true) }
                if (item != null) {
                    val arr = JSONArray()
                    allItems.map { if (it.id == item.id) it.copy(banner = value) else it }.forEach { m ->
                        arr.put(JSONObject().apply { put("id",m.id);put("title",m.title);put("category",m.category);put("year",m.year);put("poster",m.poster);put("banner",m.banner);put("synopsis",m.synopsis) })
                    }
                    prefs.edit().putString("items",arr.toString()).apply();refresh++
                }
            }
        )
        if (showSeasonJson) SeasonJsonDialog(
            defaultSeries = query,
            onDismiss = { showSeasonJson = false },
            onExport = { fileName, json ->
                pendingSeasonJson = json
                showSeasonJson = false
                exportSeasonJson.launch(fileName)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaEditorDialog(
    initial: MediaItem?,
    category: String,
    onDismiss: () -> Unit,
    onSave: (MediaItem) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var year by remember(initial) { mutableStateOf(initial?.year.orEmpty()) }
    var driveId by remember(initial) { mutableStateOf(initial?.id.orEmpty()) }
    var poster by remember(initial) { mutableStateOf(initial?.poster.orEmpty()) }
    var banner by remember(initial) { mutableStateOf(initial?.banner.orEmpty()) }
    var synopsis by remember(initial) { mutableStateOf(initial?.synopsis.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo contenido" else "Editar contenido") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 520.dp)) {
                Text("Categoría: $category", color = Purple, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(year, { year = it }, label = { Text("Año") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(driveId, { driveId = it }, label = { Text("ID de Google Drive") }, singleLine = true)
                OutlinedTextField(poster, { poster = it }, label = { Text("URL del póster") }, singleLine = true)
                OutlinedTextField(banner, { banner = it }, label = { Text("URL del banner") }, singleLine = true)
                OutlinedTextField(synopsis, { synopsis = it }, label = { Text("Sinopsis") }, minLines = 3)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank() && driveId.isNotBlank()) {
                    onSave(MediaItem(driveId.trim(), title.trim(), category, year.trim(), poster.trim(), banner.trim(), synopsis.trim()))
                }
            }) { Text("Guardar", color = Purple) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = Panel,
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}
