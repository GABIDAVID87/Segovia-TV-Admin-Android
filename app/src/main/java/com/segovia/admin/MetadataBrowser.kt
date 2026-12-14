package com.segovia.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

private data class MetaResult(val source:String,val id:String,val title:String,val kind:String,val year:String,val overview:String,val poster:String,val banner:String)
private enum class MetaSection(val label:String){ SYNOPSIS("Sinopsis"), SEASON("Sinopsis temporada"), POSTERS("Pósters"), BANNERS("Banners") }

private fun metaGet(url:String,headers:Map<String,String> = emptyMap()):JSONObject {
    val c=URL(url).openConnection() as HttpURLConnection
    c.connectTimeout=12000;c.readTimeout=15000;c.requestMethod="GET"
    headers.forEach{(k,v)->c.setRequestProperty(k,v)}
    try {
        val code=c.responseCode
        val stream=if(code in 200..299)c.inputStream else c.errorStream
        val body=stream.bufferedReader().use{it.readText()}
        if(code !in 200..299) error("HTTP $code: $body")
        return JSONObject(body)
    } finally { c.disconnect() }
}
private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MetadataBrowserDialog(query:String,prefs:android.content.SharedPreferences,onDismiss:()->Unit,onUseSynopsis:(String)->Unit,onUsePoster:(String)->Unit,onUseBanner:(String)->Unit){
    var section by remember{mutableStateOf(MetaSection.SYNOPSIS)}
    var source by remember{mutableStateOf("TMDB")}
    var tmdbKey by remember{mutableStateOf(prefs.getString("tmdb_key","").orEmpty())}
    var tvdbKey by remember{mutableStateOf(prefs.getString("tvdb_key","").orEmpty())}
    var fanartKey by remember{mutableStateOf(prefs.getString("fanart_key","").orEmpty())}
    var results by remember{mutableStateOf<List<MetaResult>>(emptyList())}
    var selected by remember{mutableStateOf<MetaResult?>(null)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var season by remember{mutableStateOf("1")}
    var episodes by remember{mutableStateOf<List<Pair<String,String>>>(emptyList())}
    var showKeys by remember{mutableStateOf(false)}
    val scope= rememberCoroutineScope()
    fun search(){
        if(tmdbKey.isBlank() && tvdbKey.isBlank()){error="Configurá al menos la API Key de TMDB o TVDB en Fuentes.";showKeys=true;return}
        busy=true;error="";results=emptyList();selected=null;episodes=emptyList()
        scope.launch{
            try{
                val found=withContext(Dispatchers.IO){
                    val out=mutableListOf<MetaResult>()
                    if(tmdbKey.isNotBlank()){
                        val j=metaGet("https://api.themoviedb.org/3/search/multi?api_key=${enc(tmdbKey)}&language=es-ES&query=${enc(query)}")
                        val a=j.optJSONArray("results")
                        if(a!=null) for(i in 0 until a.length()){
                            val o=a.getJSONObject(i);val kind=o.optString("media_type")
                            if(kind!="movie"&&kind!="tv")continue
                            out.add(MetaResult("TMDB",o.optString("id"),o.optString(if(kind=="movie")"title" else "name"),kind,o.optString(if(kind=="movie")"release_date" else "first_air_date").take(4),o.optString("overview"),o.optString("poster_path").takeIf{it.isNotBlank()}?.let{"https://image.tmdb.org/t/p/w500$it"}.orEmpty(),o.optString("backdrop_path").takeIf{it.isNotBlank()}?.let{"https://image.tmdb.org/t/p/w1280$it"}.orEmpty()))
                        }
                    }
                    if(tvdbKey.isNotBlank()){
                        val token=tvdbLogin(tvdbKey)
                        val j=metaGet("https://api4.thetvdb.com/v4/search?query=${enc(query)}",mapOf("Authorization" to "Bearer $token"))
                        val a=j.optJSONArray("data")
                        if(a!=null)for(i in 0 until a.length()){
                            val o=a.getJSONObject(i);val name=o.optString("name")
                            if(name.isBlank())continue
                            out.add(MetaResult("TVDB",o.optString("tvdb_id",o.optString("id")),name,o.optString("type"),o.optString("year"),o.optString("overview"),o.optString("image_url"),""))
                        }
                    }
                    out
                }
                results=found.distinctBy{it.source+it.id}
                if(found.isEmpty())error="No se encontraron coincidencias. Probá otro título o revisá las claves."
            }catch(e:Exception){error=e.message?: "No se pudo consultar las fuentes."}
            finally{busy=false}
        }
    }
    AlertDialog(onDismissRequest=onDismiss,title={Text("Buscador de metadatos")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=620.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(query,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                MetaSection.values().forEach { item -> FilterChip(selected=section==item,onClick={section=item},label={Text(item.label)}) }
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("TMDB","TVDB","Fanart.tv").forEach { v -> FilterChip(selected=source==v,onClick={source=v},label={Text(v)}) }
                TextButton(onClick={showKeys=true}){Text("Fuentes")}
            }
            if(showKeys){
                OutlinedTextField(tmdbKey,{tmdbKey=it},label={Text("TMDB API Key v3")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(tvdbKey,{tvdbKey=it},label={Text("TVDB API Key")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(fanartKey,{fanartKey=it},label={Text("Fanart.tv Client Key")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(onClick={prefs.edit().putString("tmdb_key",tmdbKey.trim()).putString("tvdb_key",tvdbKey.trim()).putString("fanart_key",fanartKey.trim()).apply();showKeys=false;search()},modifier=Modifier.fillMaxWidth()){Text("Guardar claves y buscar")}
            }else{
                Button(onClick={search()},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(busy)"Consultando APIs…" else "Buscar en fuentes")}
            }
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            if(source=="Fanart.tv")Text("Fanart.tv aporta imágenes por ID de TMDB/TVDB. Elegí primero un resultado de esas fuentes; luego se consulta su catálogo de arte. La clave se configura en Fuentes.")
            if(section==MetaSection.SEASON && selected!=null)OutlinedTextField(season,{season=it.filter(Char::isDigit)},label={Text("Temporada")},singleLine=true)
            if(section==MetaSection.SYNOPSIS && selected!=null){
                Text("Fuente: ${selected!!.source}",color=MaterialTheme.colorScheme.primary)
                Text(selected!!.overview.ifBlank{"Esta fuente no ofrece sinopsis para este resultado."})
                Button(onClick={onUseSynopsis(selected!!.overview);onDismiss()},enabled=selected!!.overview.isNotBlank()){Text("Usar esta sinopsis")}
            }
            LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.weight(1f)){
                items(results){r->
                    Card(onClick={selected=r},colors=CardDefaults.cardColors(containerColor=if(selected==r)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)){
                        Column(Modifier.padding(10.dp)){
                            Text(r.title,fontWeight=FontWeight.Bold)
                            Text("${r.source} · ${r.kind} · ${r.year}",style=MaterialTheme.typography.labelSmall)
                            if(section==MetaSection.SYNOPSIS)Text(r.overview,maxLines=3)
                            if(section==MetaSection.POSTERS && r.poster.isNotBlank()) {
                                AsyncImage(model=r.poster,contentDescription="Póster de ${r.title}",modifier=Modifier.fillMaxWidth().height(230.dp),contentScale=ContentScale.Fit)
                                TextButton(onClick={onUsePoster(r.poster);onDismiss()}){Text("Seleccionar este póster")}
                            }
                            if(section==MetaSection.BANNERS && r.banner.isNotBlank()) {
                                AsyncImage(model=r.banner,contentDescription="Banner de ${r.title}",modifier=Modifier.fillMaxWidth().height(150.dp),contentScale=ContentScale.Crop)
                                TextButton(onClick={onUseBanner(r.banner);onDismiss()}){Text("Seleccionar este banner")}
                            }
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Cerrar")}})
}

private fun tvdbLogin(apiKey:String):String{
    val c=URL("https://api4.thetvdb.com/v4/login").openConnection() as HttpURLConnection
    c.connectTimeout=12000;c.readTimeout=15000;c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/json")
    try{
        c.outputStream.use{it.write(JSONObject().put("apikey",apiKey).toString().toByteArray())}
        val code=c.responseCode;val stream=if(code in 200..299)c.inputStream else c.errorStream
        val body=stream.bufferedReader().use{it.readText()};if(code !in 200..299)error("TVDB HTTP $code: $body")
        return JSONObject(body).getJSONObject("data").getString("token")
    }finally{c.disconnect()}
}
