package com.enskygr.golhaber.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enskygr.golhaber.R
import com.enskygr.golhaber.data.Leagues
import com.enskygr.golhaber.data.Match
import com.enskygr.golhaber.data.NewsTopic
import com.enskygr.golhaber.data.TeamPage
import com.enskygr.golhaber.data.resultFor
import com.enskygr.golhaber.data.teamMatches
import com.enskygr.golhaber.ui.theme.GH
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val tr = Locale("tr", "TR")
private val dayMonth = DateTimeFormatter.ofPattern("d MMM", tr)

/** "Bugün", "Yarın", "4 gün sonra", "12 Oca" */
fun whenText(i: Instant): String {
    val d = i.atZone(ZoneId.systemDefault()).toLocalDate()
    val days = ChronoUnit.DAYS.between(LocalDate.now(), d)
    return when {
        days == 0L -> "Bugün"
        days == 1L -> "Yarın"
        days in 2..7 -> "$days gün sonra"
        else -> d.format(dayMonth)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamScreen(vm: MainViewModel) {
    LaunchedEffect(vm.favoriteTeams) { vm.ensureTeam() }
    if (vm.favoriteTeams.isEmpty()) {
        CenterMessage(
            R.drawable.ic_shield, "Takımını seç",
            "Sıradaki maçı, son sonuçları ve ligdeki yeri burada görünür. Gol atınca da haber veririz.",
            "Takım ekle",
        ) { vm.openPicker() }
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.favoriteTeams.sorted(), key = { it }) { t -> Chip(t, t == vm.selectedTeam, { vm.selectTeam(t) }) }
            item(key = "+") { Chip("+ Ekle", false, { vm.openPicker() }) }
        }
        PullToRefreshBox(
            isRefreshing = vm.teamLoading && vm.teamPage != null,
            onRefresh = { vm.refreshTeam() },
            modifier = Modifier.fillMaxSize(),
        ) {
            val page = vm.teamPage
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
            ) {
                when {
                    page != null -> {
                        val next = page.schedule.upcoming.firstOrNull()
                        if (next != null) item(key = "next") {
                            FeaturedMatch(next, label = (if (next.isLive) "Şu an oynuyor" else "Sıradaki maç") + " · " + next.league.name) { vm.openMatch(next) }
                        }
                        item(key = "summary") { TeamSummary(page) { vm.selectTopic(NewsTopic(vm.selectedTeam ?: page.ref.name, "${vm.selectedTeam ?: page.ref.name} transfer")); vm.tab = TAB_NEWS } }
                        matchSection("Son maçlar", page.schedule.past.take(6), vm) { m ->
                            ResultBox(m.resultFor(page.ref.id), 28)
                        }
                        matchSection("Gelecek maçlar", page.schedule.upcoming.drop(1).take(8), vm) { m ->
                            Text(
                                m.kickoff.atZone(ZoneId.systemDefault()).format(dayMonth),
                                color = GH.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                            )
                        }
                        if (page.schedule.past.isEmpty() && page.schedule.upcoming.isEmpty()) item(key = "none") {
                            CenterMessage(R.drawable.ic_pitch, "Maç bulunamadı", "Bu takımın fikstürü henüz yayınlanmamış.")
                        }
                    }
                    vm.teamError != null -> item {
                        CenterMessage(R.drawable.ic_shield, "Takım yüklenemedi", vm.teamError ?: "", "Tekrar dene") { vm.refreshTeam() }
                    }
                    else -> item { LoadingBlock() }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.matchSection(
    title: String, list: List<Match>, vm: MainViewModel, leading: @Composable (Match) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = title) {
        Heading(title, Modifier.padding(top = 18.dp, bottom = 8.dp))
        Panel {
            list.forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(color = GH.Line)
                MatchRow(m, followed = false, favorite = false, onFollow = null, onOpen = { vm.openMatch(m) }, leading = { leading(m) })
            }
        }
    }
}

@Composable
private fun TeamSummary(p: TeamPage, onNews: () -> Unit) {
    Panel(Modifier.padding(top = 12.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLogo(p.ref.logo, p.ref.name, 40.dp)
                HSpace(12)
                Column(Modifier.weight(1f)) {
                    Heading(p.ref.name, size = 24)
                    val r = p.row
                    Text(
                        if (r != null) "${p.leagueName}, ${r.rank}. sıra, ${r.points} puan" else p.leagueName,
                        color = GH.Muted, fontSize = 15.sp,
                    )
                }
            }
            val form = p.schedule.past.take(5).reversed()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                form.forEach { ResultBox(it.resultFor(p.ref.id)) }
                Box(Modifier.weight(1f))
                Button(
                    onClick = onNews,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GH.Surface2, contentColor = GH.Text),
                ) { Text("Transfer haberleri", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ---------------------------------------------------------------- Takım seçici

@Composable
fun TeamPickerScreen(vm: MainViewModel) {
    BackHandler { vm.closePicker() }
    Column(Modifier.fillMaxSize().background(GH.Bg).navigationBarsPadding()) {
        PageBar("Takımlarını seç", onBack = vm::closePicker)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Leagues.all.filterNot { it.code.startsWith("uefa.") }, key = { it.code }) { lg ->
                Chip(lg.short, lg == vm.pickerLeague, { vm.selectPickerLeague(lg) })
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            when {
                vm.pickerRows.isNotEmpty() -> items(vm.pickerRows, key = { it.teamId.ifBlank { it.team } }) { r ->
                    val sel = teamMatches(r.team, vm.favoriteTeams)
                    val toggle = { vm.toggleTeam(r, vm.pickerLeague) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(GH.Surface)
                            .clickable(onClick = toggle)
                            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TeamLogo(r.logo, r.team, 28.dp)
                        HSpace(12)
                        Text(r.team, Modifier.weight(1f), color = GH.Text, fontSize = 16.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                        Checkbox(
                            checked = sel, onCheckedChange = { toggle() },
                            modifier = Modifier.size(48.dp),
                            colors = CheckboxDefaults.colors(checkedColor = GH.Green, checkmarkColor = GH.OnGreen, uncheckedColor = GH.Muted),
                        )
                    }
                }
                vm.pickerLoading -> item { LoadingBlock() }
                else -> item {
                    CenterMessage(R.drawable.ic_shield, "Takımlar yüklenemedi", "İnternet bağlantını kontrol et.", "Tekrar dene") {
                        vm.selectPickerLeague(vm.pickerLeague)
                    }
                }
            }
        }
    }
}
