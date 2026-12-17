package com.enskygr.golhaber.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enskygr.golhaber.R
import com.enskygr.golhaber.data.Goal
import com.enskygr.golhaber.data.Match
import com.enskygr.golhaber.data.MatchState
import com.enskygr.golhaber.data.TeamSide
import com.enskygr.golhaber.ui.theme.GH
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val tr = Locale("tr", "TR")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(vm: MainViewModel) {
    Column(Modifier.fillMaxSize()) {
        DayStrip(vm.dayOffset, vm::setDay)
        val liveCount = vm.matches.count { it.isLive }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (liveCount > 0 || vm.liveOnly) item(key = "live") {
                Chip("Canlı $liveCount", vm.liveOnly, { vm.liveOnly = !vm.liveOnly }, dot = true)
            }
            item(key = "all") {
                Chip("Tümü", vm.selectedLeague == null && !vm.liveOnly, { vm.selectedLeague = null; vm.liveOnly = false })
            }
            items(vm.enabledLeagueList(), key = { it.code }) { lg ->
                Chip(lg.short, vm.selectedLeague == lg.code, { vm.selectedLeague = if (vm.selectedLeague == lg.code) null else lg.code })
            }
        }
        PullToRefreshBox(
            isRefreshing = vm.scoresLoading && vm.matches.isNotEmpty(),
            onRefresh = { vm.refreshScores() },
            modifier = Modifier.fillMaxSize(),
        ) {
            val list = vm.visibleMatches()
            val featured = vm.featuredMatch()
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
            ) {
                when {
                    vm.scoresLoading && list.isEmpty() -> item { LoadingBlock() }
                    vm.scoresError != null && list.isEmpty() -> item {
                        CenterMessage(R.drawable.ic_pitch, "Bağlantı sorunu", vm.scoresError ?: "", "Tekrar dene") { vm.refreshScores() }
                    }
                    list.isEmpty() && vm.liveOnly -> item {
                        CenterMessage(R.drawable.ic_pitch, "Şu an canlı maç yok", "Günün bütün maçlarını görmek için filtreyi kaldır.", "Tümünü göster") {
                            vm.liveOnly = false; vm.selectedLeague = null
                        }
                    }
                    list.isEmpty() -> item {
                        CenterMessage(R.drawable.ic_pitch, "Bu tarihte maç yok", "Başka bir gün seç ya da Ayarlar'dan lig ekle.")
                    }
                    else -> {
                        if (featured != null) item(key = "featured") { FeaturedMatch(featured) { vm.openMatch(featured) } }
                        list.groupBy { it.league }.forEach { (lg, ms) ->
                            item(key = "lg_${lg.code}") {
                                Heading(lg.name, Modifier.padding(top = 18.dp, bottom = 8.dp))
                                Panel {
                                    ms.forEachIndexed { i, m ->
                                        if (i > 0) HorizontalDivider(color = GH.Line)
                                        MatchRow(
                                            m,
                                            followed = m.id in vm.followed,
                                            favorite = vm.isFavorite(m),
                                            onFollow = { vm.toggleFollow(m) },
                                            onOpen = { vm.openMatch(m) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val DAYS = 7

@Composable
private fun DayStrip(selected: Int, onSelect: (Int) -> Unit) {
    val today = LocalDate.now()
    val wkFmt = DateTimeFormatter.ofPattern("EEE", tr)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selected + DAYS - 2).coerceAtLeast(0))
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items((-DAYS..DAYS).toList(), key = { it }) { off ->
            val d = today.plusDays(off.toLong())
            val label = when (off) {
                -1 -> "Dün"
                0 -> "Bugün"
                1 -> "Yarın"
                else -> d.format(wkFmt).replaceFirstChar { it.titlecase(tr) }
            }
            val sel = off == selected
            Column(
                Modifier
                    .width(60.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) GH.Green else GH.Bg)
                    .clickable { onSelect(off) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, color = if (sel) GH.OnGreen else GH.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(
                    "${d.dayOfMonth}", color = if (sel) GH.OnGreen else GH.Text,
                    fontFamily = GH.Display, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Öne çıkan maç

@Composable
fun FeaturedMatch(m: Match, label: String = m.league.name, onOpen: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .pitch()
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = GH.ChalkDim, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            PitchTeam(m.home, Modifier.weight(1f))
            ScoreBlock(m, m.home.score, m.away.score, m.statusText)
            PitchTeam(m.away, Modifier.weight(1f))
        }
        if (m.goals.isNotEmpty() && m.state != MatchState.PRE) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                GoalColumn(m.goals.filter { it.home }, TextAlign.End, Modifier.weight(1f))
                GoalColumn(m.goals.filter { !it.home }, TextAlign.Start, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun PitchTeam(t: TeamSide, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(GH.Chalk), contentAlignment = Alignment.Center) {
            TeamLogo(t.logo, t.name, 42.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            t.shortName, color = GH.Chalk, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Çim üstündeki büyük skor ya da başlama saati. */
@Composable
fun ScoreBlock(m: Match, home: Int?, away: Int?, status: String) {
    Column(Modifier.width(124.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val pre = m.state == MatchState.PRE || m.state == MatchState.CANCELLED
        Text(
            if (pre) m.statusText else "${home ?: 0}–${away ?: 0}",
            color = GH.Chalk, fontFamily = GH.Display, fontWeight = FontWeight.Bold,
            fontSize = if (pre) 40.sp else 58.sp, lineHeight = if (pre) 44.sp else 60.sp, maxLines = 1,
        )
        when {
            m.isLive -> Row(
                Modifier.clip(RoundedCornerShape(6.dp)).background(GH.CardYellow).padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveDot(7, GH.CardRed); HSpace(6)
                Text(if (status == "İY") "Devre arası" else status, color = GH.Pitch, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            else -> Text(
                when {
                    m.state == MatchState.CANCELLED -> "Ertelendi"
                    m.state == MatchState.PRE -> whenText(m.kickoff)
                    m.statusText == "UZ" -> "Uzatmalar sonu"
                    m.statusText == "Pen." -> "Penaltılar sonu"
                    else -> "Maç sonu"
                },
                color = GH.ChalkDim, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            )
        }
    }
}

fun goalText(g: Goal): String = buildString {
    append(g.player)
    if (g.penalty) append(" (P)")
    if (g.ownGoal) append(" (KK)")
    append(" ").append(g.minute)
}

@Composable
private fun GoalColumn(goals: List<Goal>, align: TextAlign, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        goals.forEach {
            Text(
                goalText(it), Modifier.fillMaxWidth(), color = GH.Chalk, fontSize = 13.sp, textAlign = align,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- Maç satırı

@Composable
fun MatchRow(
    m: Match, followed: Boolean, favorite: Boolean, onFollow: (() -> Unit)?, onOpen: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val post = m.state == MatchState.POST
    val h = m.home.score ?: 0
    val a = m.away.score ?: 0
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (favorite) GH.Green.copy(alpha = 0.07f) else GH.Surface)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = if (onFollow != null) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(50.dp), contentAlignment = Alignment.CenterStart) {
            if (leading != null) leading() else StatusCell(m)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            TeamLine(m.home, m, dim = post && h < a, bold = post && h > a, reds = m.redCards.count { it.home })
            TeamLine(m.away, m, dim = post && a < h, bold = post && a > h, reds = m.redCards.count { !it.home })
            if (m.goals.isNotEmpty() && m.state != MatchState.PRE) {
                Text(
                    m.goals.joinToString(" · ") { goalText(it) },
                    color = GH.Muted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onFollow != null) {
            IconButton(onClick = onFollow, enabled = !post) {
                Icon(
                    painterResource(if (followed) R.drawable.ic_bell_on else R.drawable.ic_bell),
                    contentDescription = if (followed) "Bildirimleri kapat" else "Bu maçı takip et",
                    tint = if (followed) GH.Green else GH.Muted.copy(alpha = if (post) 0.35f else 1f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusCell(m: Match) {
    Text(
        m.statusText,
        color = when (m.state) {
            MatchState.LIVE -> GH.Live
            MatchState.PRE -> GH.Text
            MatchState.POST -> GH.Muted
            MatchState.CANCELLED -> GH.Gold
        },
        fontFamily = GH.Display, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1,
    )
}

@Composable
private fun TeamLine(t: TeamSide, m: Match, dim: Boolean, bold: Boolean, reds: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamLogo(t.logo, t.name, 22.dp)
        HSpace(9)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t.name,
                modifier = Modifier.weight(1f, fill = false),
                color = if (dim) GH.Muted else GH.Text,
                fontSize = 16.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            repeat(reds.coerceAtMost(3)) { HSpace(5); PlayingCard(GH.CardRed) }
        }
        if (m.state != MatchState.PRE && m.state != MatchState.CANCELLED) {
            Text(
                "${t.score ?: 0}",
                modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                color = if (m.isLive) GH.Live else if (dim) GH.Muted else GH.Text,
                fontFamily = GH.Display, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}
