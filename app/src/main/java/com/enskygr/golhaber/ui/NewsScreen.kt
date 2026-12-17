package com.enskygr.golhaber.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enskygr.golhaber.R
import com.enskygr.golhaber.data.NewsItem
import com.enskygr.golhaber.ui.theme.GH
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun relativeTime(i: Instant?): String {
    if (i == null) return ""
    val d = Duration.between(i, Instant.now())
    return when {
        d.toMinutes() < 1 -> "az önce"
        d.toMinutes() < 60 -> "${d.toMinutes()} dk önce"
        d.toHours() < 24 -> "${d.toHours()} sa önce"
        d.toDays() < 7 -> "${d.toDays()} gün önce"
        else -> i.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", Locale("tr", "TR")))
    }
}

private fun isFresh(i: Instant?) = i != null && Duration.between(i, Instant.now()).toMinutes() < 60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val open: (NewsItem) -> Unit = { n ->
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(n.link))) }
    }
    val share: (NewsItem) -> Unit = { n ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${n.title}\n${n.link}")
        runCatching { ctx.startActivity(Intent.createChooser(send, "Haberi paylaş")) }
    }
    val list = if (vm.showSaved) vm.savedNews else vm.news
    val savedLinks = vm.savedNews.map { it.link }.toSet()
    Column(Modifier.fillMaxSize()) {
        SearchBox(vm.newsQuery, onSearch = vm::searchNews)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (vm.savedNews.isNotEmpty() || vm.showSaved) item(key = "#saved") {
                Chip("Kaydettiklerim", vm.showSaved, { vm.openSaved() })
            }
            items(vm.newsTopics(), key = { it.label }) { t ->
                Chip(t.label, !vm.showSaved && vm.newsQuery.isBlank() && vm.topic.label == t.label, { vm.selectTopic(t) })
            }
        }
        PullToRefreshBox(
            isRefreshing = !vm.showSaved && vm.newsLoading && list.isNotEmpty(),
            onRefresh = { if (!vm.showSaved) vm.refreshNews() },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
            ) {
                when {
                    vm.showSaved && list.isEmpty() -> item {
                        CenterMessage(R.drawable.ic_save, "Kayıtlı haber yok", "Bir haberin altındaki yer imine dokun, burada dursun.")
                    }
                    !vm.showSaved && vm.newsLoading && list.isEmpty() -> item { LoadingBlock() }
                    !vm.showSaved && vm.newsError != null && list.isEmpty() -> item {
                        CenterMessage(R.drawable.ic_news, "Bağlantı sorunu", vm.newsError ?: "", "Tekrar dene") { vm.refreshNews() }
                    }
                    list.isEmpty() -> item {
                        CenterMessage(
                            R.drawable.ic_news, "Haber bulunamadı",
                            if (vm.newsQuery.isBlank()) "Bu konuda son 7 günde haber çıkmamış." else "\"${vm.newsQuery}\" için son 7 günde haber çıkmamış.",
                        )
                    }
                    else -> itemsIndexed(list, key = { _, n -> n.link }) { i, n ->
                        if (i > 0) HorizontalDivider(color = GH.Line)
                        NewsStory(n, lead = i == 0, saved = n.link in savedLinks, { open(n) }, { vm.toggleSaved(n) }, { share(n) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBox(query: String, onSearch: (String) -> Unit) {
    var text by rememberSaveable(query) { mutableStateOf(query) }
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text("Oyuncu ya da takım ara", color = GH.Muted, fontSize = 16.sp) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = GH.Muted) },
        trailingIcon = {
            if (text.isNotEmpty()) IconButton(onClick = { text = ""; focus.clearFocus(); if (query.isNotEmpty()) onSearch("") }) {
                Icon(Icons.Filled.Close, contentDescription = "Aramayı temizle", tint = GH.Muted)
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSearch(text) }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GH.Green, unfocusedBorderColor = GH.Line,
            focusedContainerColor = GH.Surface, unfocusedContainerColor = GH.Surface,
            focusedTextColor = GH.Text, unfocusedTextColor = GH.Text, cursorColor = GH.Green,
        ),
    )
}

/** Gazete sayfası gibi: ilk haber manşet, gerisi başlık listesi. */
@Composable
private fun NewsStory(n: NewsItem, lead: Boolean, saved: Boolean, onOpen: () -> Unit, onSave: () -> Unit, onShare: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(top = if (lead) 8.dp else 14.dp, bottom = 2.dp)) {
        Text(
            n.title,
            color = GH.Text,
            fontFamily = if (lead) GH.Display else null,
            fontSize = if (lead) 32.sp else 17.sp,
            lineHeight = if (lead) 35.sp else 23.sp,
            fontWeight = if (lead) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = if (lead) 6 else 4,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                n.source, color = GH.Green, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            HSpace(8)
            val fresh = isFresh(n.published)
            Text(
                relativeTime(n.published), color = if (fresh) GH.Live else GH.Muted, fontSize = 14.sp,
                fontWeight = if (fresh) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSave) {
                Icon(
                    painterResource(if (saved) R.drawable.ic_saved else R.drawable.ic_save),
                    contentDescription = if (saved) "Kayıtlardan çıkar" else "Haberi kaydet",
                    tint = if (saved) GH.Green else GH.Muted, modifier = Modifier.size(21.dp),
                )
            }
            IconButton(onClick = onShare) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = "Haberi paylaş", tint = GH.Muted, modifier = Modifier.size(21.dp))
            }
        }
    }
}
