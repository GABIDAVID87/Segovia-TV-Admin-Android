package com.segovia.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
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
    var selectedTab by remember { mutableStateOf("Películas") }
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MediaItem?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var showSeasonJson by remember { mutableStateOf(false) }
    var showMetadataBrowser by remember { mutableStateOf(false) }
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
        it.category == selectedTab && (query.isBlank() || it.title.contains(query, true))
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
                        Icon(Icons.Default.Settings, contentDescription = "Configuración", tint = Muted)
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Buscar película o serie…", color = Muted) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
                        trailingIcon = { IconButton(onClick = { if (query.isNotBlank()) showMetadataBrowser = true }) { Icon(Icons.Default.Search, contentDescription = "Buscar metadatos", tint = Purple) } },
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
            floatingActionButton = {
                FloatingActionButton(onClick = { editing = null; showEditor = true }, containerColor = Purple, contentColor = Color.White) {
                    Icon(Icons.Default.Add, contentDescription = "Agregar contenido")
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    listOf("Películas", "Series", "Kids").forEach { tab ->
                        val icon = when (tab) {
                            "Películas" -> Icons.Default.Movie
                            "Series" -> Icons.Default.Tv
                            else -> Icons.Default.ChildCare
                        }
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab; query = "" },
                            icon = { Icon(icon, contentDescription = tab) },
                            label = { Text(tab) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, indicatorColor = Ink, selectedTextColor = Purple)
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(selectedTab, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${visible.size} elementos · edición manual", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (selectedTab != "Películas") TextButton(onClick = { showSeasonJson = true }) { Text("JSON temporada", color = Purple) }
                    AssistChip(onClick = { }, label = { Text("APIs próximamente") }, leadingIcon = { Icon(Icons.Default.Image, null) })
                }
                Spacer(Modifier.height(12.dp))
                if (visible.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(if (selectedTab == "Series") Icons.Default.Tv else Icons.Default.Movie, null, tint = Purple, modifier = Modifier.size(54.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Todavía no hay contenido", fontWeight = FontWeight.SemiBold)
                        Text("Agregá un elemento para administrar sus metadatos.", color = Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { editing = null; showEditor = true }, colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Agregar contenido")
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(visible, key = { it.id }) { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { editing = item; showEditor = true },
                                colors = CardDefaults.cardColors(containerColor = Panel),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(58.dp, 82.dp).background(Ink, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Movie, null, tint = Purple)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, fontWeight = FontWeight.Bold)
                                        Text(item.year.ifBlank { "Año sin definir" }, color = Muted, style = MaterialTheme.typography.bodySmall)
                                        Text(if (item.poster.isNotBlank() || item.banner.isNotBlank()) "Imágenes configuradas" else "Faltan imágenes", color = Purple, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Icon(Icons.Default.Edit, null, tint = Muted)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showEditor) {
            MediaEditorDialog(
                initial = editing,
                category = selectedTab,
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
