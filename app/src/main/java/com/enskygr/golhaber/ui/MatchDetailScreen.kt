package com.enskygr.golhaber.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enskygr.golhaber.R
import com.enskygr.golhaber.data.EventKind
import com.enskygr.golhaber.data.Lineup
import com.enskygr.golhaber.data.LineupPlayer
import com.enskygr.golhaber.data.Match
import com.enskygr.golhaber.data.MatchDetail
import com.enskygr.golhaber.data.MatchEvent
import com.enskygr.golhaber.data.MatchState
import com.enskygr.golhaber.data.StatLine
import com.enskygr.golhaber.data.resultFor
import com.enskygr.golhaber.ui.theme.GH
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MatchDetailScreen(vm: MainViewModel) {
    val m = vm.currentMatch ?: return
    BackHandler { vm.closeMatch() }
    var tab by rememberSaveable(m.id) { mutableIntStateOf(0) }
    val d = vm.detail

    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().background(GH.Bg).navigationBarsPadding()) {
        PageBar(m.league.name, onBack = vm::closeMatch) {
            IconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText(m, d))
                runCatching { ctx.startActivity(Intent.createChooser(send, "Maçı paylaş")) }
            }) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = "Maçı paylaş", tint = GH.Text, modifier = Modifier.size(22.dp))
            }
            if (m.state != MatchState.POST) IconButton(onClick = { vm.toggleFollow(m) }) {
                val on = m.id in vm.followed
                Icon(
                    painterResource(if (on) R.drawable.ic_bell_on else R.drawable.ic_bell),
                    contentDescription = if (on) "Bildirimleri kapat" else "Bu maçı takip et",
                    tint = if (on) GH.Green else GH.Text, modifier = Modifier.size(22.dp),
                )
            }
        }

        Header(m, d)

        Segmented(
            options = listOf("Olaylar", "İstatistik", "Kadro", "Form"),
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        LaunchedEffect(tab, m.id) { if (tab == 3) vm.ensureForms() }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            when {
                tab == 3 -> formTab(m, vm.forms)
                vm.detailLoading && d == null -> item { LoadingBlock() }
                d == null && vm.detailError != null && !(tab == 0 && fallbackEvents(m).isNotEmpty()) -> item {
                    CenterMessage(R.drawable.ic_pitch, "Bağlantı sorunu", vm.detailError ?: "", "Tekrar dene") { vm.retryDetail() }
                }
                tab == 0 -> eventsTab(m, d)
                tab == 1 -> statsTab(m, d)
                else -> lineupsTab(m, d)
            }
        }
    }
}

// ---------------------------------------------------------------- Üst bilgi

private val dayFmt = DateTimeFormatter.ofPattern("d MMMM EEEE · HH:mm", Locale("tr", "TR"))

@Composable
private fun Header(m: Match, d: MatchDetail?) {
    val homeScore = d?.homeScore ?: m.home.score
    val awayScore = d?.awayScore ?: m.away.score
    val status = when {
        m.state == MatchState.LIVE -> d?.statusText ?: m.statusText
        else -> m.statusText
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(PanelShape)
            .pitch()
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PitchTeam(m.home, Modifier.weight(1f))
            ScoreBlock(m, homeScore, awayScore, status)
            PitchTeam(m.away, Modifier.weight(1f))
        }
        val info = listOfNotNull(
            m.kickoff.atZone(ZoneId.systemDefault()).format(dayFmt),
            d?.venue,
            d?.referee?.let { "Hakem: $it" },
            d?.attendance?.let { "Seyirci: %,d".format(Locale("tr", "TR"), it) },
        )
        Spacer(Modifier.height(12.dp))
        info.forEach { Text(it, color = GH.ChalkDim, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center) }
    }
}

private fun shareText(m: Match, d: MatchDetail?): String {
    val when_ = m.kickoff.atZone(ZoneId.systemDefault()).format(dayFmt)
    if (m.state == MatchState.PRE || m.state == MatchState.CANCELLED) return "${m.home.name} - ${m.away.name}\n${m.league.name}, $when_"
    val score = "${d?.homeScore ?: m.home.score ?: 0}-${d?.awayScore ?: m.away.score ?: 0}"
    val state = if (m.isLive) "Canlı, ${d?.statusText ?: m.statusText}" else "Maç sonu"
    val goals = m.goals.joinToString("\n") { goalText(it) }
    return listOf("${m.home.name} $score ${m.away.name}", "${m.league.name}, $state", goals).filter { it.isNotBlank() }.joinToString("\n")
}

// ---------------------------------------------------------------- Olaylar

/** Özet servisinden olay gelmezse skor listesindeki gol ve kırmızı kartlar gösterilir. */
private fun fallbackEvents(m: Match): List<MatchEvent> {
    val goals = m.goals.map {
        MatchEvent(
            kind = when { it.ownGoal -> EventKind.OWN_GOAL; it.penalty -> EventKind.PEN_GOAL; else -> EventKind.GOAL },
            minute = it.minute, home = it.home, player = it.player, second = null,
        )
    }
    val reds = m.redCards.map { MatchEvent(EventKind.RED, it.minute, it.home, it.player, null) }
    return (goals + reds).sortedBy { minuteValue(it.minute) }
}

private fun minuteValue(s: String): Int {
    val parts = s.replace("'", "").split("+").map { it.trim().toIntOrNull() ?: 0 }
    return parts.getOrElse(0) { 0 } * 100 + parts.getOrElse(1) { 0 }
}

private fun androidx.compose.foundation.lazy.LazyListScope.eventsTab(m: Match, d: MatchDetail?) {
    val events = d?.events?.takeIf { it.isNotEmpty() } ?: fallbackEvents(m)
    if (events.isEmpty()) {
        item {
            CenterMessage(
                R.drawable.ic_pitch,
                if (m.state == MatchState.PRE) "Maç henüz başlamadı" else "Henüz olay yok",
                if (m.state == MatchState.PRE) "Goller, kartlar ve oyuncu değişiklikleri maç başlayınca burada görünür." else "Gol ya da kart olunca burada görünür.",
            )
        }
        return
    }
    items(events.size) { i -> EventRow(events[i]) }
}

@Composable
private fun EventRow(e: MatchEvent) {
    if (e.kind == EventKind.HALF) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = GH.Line)
            Text("  İlk yarı sonu  ", color = GH.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            HorizontalDivider(Modifier.weight(1f), color = GH.Line)
        }
        return
    }
    val tag = when (e.kind) {
        EventKind.PEN_GOAL -> "Penaltı"
        EventKind.OWN_GOAL -> "Kendi kalesine"
        EventKind.PEN_MISS -> "Kaçan penaltı"
        EventKind.VAR -> "VAR"
        else -> null
    }
    val isGoal = e.kind == EventKind.GOAL || e.kind == EventKind.PEN_GOAL || e.kind == EventKind.OWN_GOAL
    val alignEnd = e.home == false

    @Composable
    fun body() {
        Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
            Text(
                e.player,
                color = if (e.kind == EventKind.SUB) GH.Green else GH.Text,
                fontSize = 16.sp,
                fontWeight = if (isGoal) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val sub = when {
                e.kind == EventKind.SUB && e.second != null -> e.second
                isGoal && e.second != null -> "Asist: ${e.second}"
                else -> tag
            }
            if (sub != null) {
                Text(
                    sub,
                    color = if (e.kind == EventKind.SUB) GH.Live.copy(alpha = 0.85f) else GH.Muted,
                    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isGoal) GH.Green.copy(alpha = 0.14f) else GH.Surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!alignEnd) {
            MinuteBadge(e.minute); HSpace(10)
            EventIcon(e.kind); HSpace(10)
            Box(Modifier.weight(1f)) { body() }
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { body() }
            HSpace(10); EventIcon(e.kind)
            HSpace(10); MinuteBadge(e.minute)
        }
    }
}

@Composable
private fun EventIcon(kind: EventKind) {
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        when (kind) {
            EventKind.YELLOW -> PlayingCard(GH.CardYellow, 12, 16)
            EventKind.RED -> PlayingCard(GH.CardRed, 12, 16)
            EventKind.SUB -> Icon(painterResource(R.drawable.ic_swap), contentDescription = "Değişiklik", tint = GH.Muted)
            EventKind.PEN_MISS -> Icon(painterResource(R.drawable.ic_notification), contentDescription = "Kaçan penaltı", tint = GH.Live)
            EventKind.GOAL, EventKind.PEN_GOAL, EventKind.OWN_GOAL ->
                Icon(painterResource(R.drawable.ic_notification), contentDescription = "Gol", tint = GH.Text)
            else -> Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(GH.Muted))
        }
    }
}

@Composable
private fun MinuteBadge(minute: String) {
    Text(
        minute.ifBlank { "–" },
        Modifier.width(44.dp).clip(RoundedCornerShape(8.dp)).background(GH.Surface2).padding(vertical = 4.dp),
        color = GH.Text, fontFamily = GH.Display, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
    )
}

// ---------------------------------------------------------------- İstatistik

private fun androidx.compose.foundation.lazy.LazyListScope.statsTab(m: Match, d: MatchDetail?) {
    val stats = d?.stats.orEmpty()
    if (stats.isEmpty()) {
        item {
            CenterMessage(R.drawable.ic_table, "İstatistik yok", if (m.state == MatchState.PRE) "İstatistikler maç başlayınca gelir." else "Bu maç için istatistik yayınlanmadı.")
        }
        return
    }
    item {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(m.home.logo, m.home.name, 22.dp)
            Spacer(Modifier.weight(1f))
            TeamLogo(m.away.logo, m.away.name, 22.dp)
        }
    }
    items(stats, key = { it.label }) { StatRow(it) }
}

@Composable
private fun StatRow(s: StatLine) {
    val total = s.homeVal + s.awayVal
    val hf = if (total > 0f) s.homeVal / total else 0.5f
    val homeLead = s.homeVal > s.awayVal
    val awayLead = s.awayVal > s.homeVal
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.home, color = if (homeLead) GH.Text else GH.Muted, fontFamily = GH.Display, fontWeight = if (homeLead) FontWeight.Bold else FontWeight.SemiBold, fontSize = 20.sp, modifier = Modifier.width(56.dp))
            Text(s.label, color = GH.Muted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(s.away, color = if (awayLead) GH.Text else GH.Muted, fontFamily = GH.Display, fontWeight = if (awayLead) FontWeight.Bold else FontWeight.SemiBold, fontSize = 20.sp, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Bar(hf, if (homeLead) GH.Green else GH.Muted, alignEnd = true, modifier = Modifier.weight(1f))
            Bar(1f - hf, if (awayLead) GH.Green else GH.Muted, alignEnd = false, modifier = Modifier.weight(1f))
        }
    }
}

/** Ortadan dışa doğru dolan çubuk: ev sahibi sağa, deplasman sola yaslı. */
@Composable
private fun Bar(fraction: Float, color: Color, alignEnd: Boolean, modifier: Modifier) {
    Box(modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)).background(GH.Line), contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(color))
    }
}

// ---------------------------------------------------------------- Kadro

private fun androidx.compose.foundation.lazy.LazyListScope.lineupsTab(m: Match, d: MatchDetail?) {
    val h = d?.homeLineup
    val a = d?.awayLineup
    if (h == null && a == null) {
        item { CenterMessage(R.drawable.ic_shield, "Kadro açıklanmadı", "İlk 11'ler genellikle maçtan yaklaşık bir saat önce açıklanır.") }
        return
    }
    if (h?.starters?.size == 11 || a?.starters?.size == 11) item(key = "pitch") { LineupPitch(m, h, a) }
    item(key = "lists") {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LineupColumn(m.home.shortName, h, Modifier.weight(1f))
            LineupColumn(m.away.shortName, a, Modifier.weight(1f))
        }
    }
}

/** Mevkiyi kaleden ileriye derinliğe çevirir (ESPN kısaltmaları: G, CD-L, LB, DM, CM-R, AM, LW, F…). */
private fun depth(pos: String): Int {
    val p = pos.uppercase().substringBefore('-')
    return when {
        p.startsWith("G") -> 0
        p in setOf("SW", "CD", "CB", "LB", "RB", "D", "LCB", "RCB") -> 1
        p == "LWB" || p == "RWB" || p == "WB" -> 2
        p.endsWith("DM") -> 3
        p.startsWith("AM") || p.endsWith("AM") -> 5
        p.endsWith("M") -> 4
        p.endsWith("W") -> 6
        else -> 7
    }
}

/** Soldan sağa sıra: sol bek en solda, sağ bek en sağda. */
private fun side(pos: String): Int {
    val p = pos.uppercase()
    return when {
        p.endsWith("-L") -> -1
        p.endsWith("-R") -> 1
        p.startsWith("L") -> -2
        p.startsWith("R") -> 2
        else -> 0
    }
}

/** İlk 11'i dizilişe göre hatlara böler: kaleci, savunma, orta saha, hücum. */
private fun lines(l: Lineup): List<List<LineupPlayer>> {
    val sorted = l.starters.sortedBy { depth(it.position) }
    val shape = l.formation.split("-").mapNotNull { it.trim().toIntOrNull() }
    val rows = if (sorted.size == 11 && shape.size >= 2 && shape.all { it > 0 } && shape.sum() == 10) {
        var i = 1
        listOf(sorted.take(1)) + shape.map { n -> sorted.subList(i, i + n).also { i += n } }
    } else {
        sorted.groupBy { depth(it.position) }.toSortedMap().values.toList()
    }
    return rows.map { row -> row.sortedBy { side(it.position) } }
}

@Composable
private fun LineupPitch(m: Match, h: Lineup?, a: Lineup?) {
    val chalk = Color.White.copy(alpha = 0.3f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(GH.Pitch)
            .drawBehind {
                val n = 12
                val sh = size.height / n
                for (i in 0 until n step 2) drawRect(GH.PitchStripe, Offset(0f, i * sh), Size(size.width, sh))
                val sw = 1.5.dp.toPx()
                val st = Stroke(sw)
                val pad = 8.dp.toPx()
                val w = size.width - 2 * pad
                val ht = size.height - 2 * pad
                drawRect(chalk, Offset(pad, pad), Size(w, ht), style = st)
                drawLine(chalk, Offset(pad, size.height / 2), Offset(pad + w, size.height / 2), sw)
                drawCircle(chalk, w * 0.14f, Offset(size.width / 2, size.height / 2), style = st)
                val bw = w * 0.5f
                val bh = ht * 0.11f
                drawRect(chalk, Offset(size.width / 2 - bw / 2, pad), Size(bw, bh), style = st)
                drawRect(chalk, Offset(size.width / 2 - bw / 2, pad + ht - bh), Size(bw, bh), style = st)
            },
    ) {
        Half(m.home.shortName, h, top = true)
        Half(m.away.shortName, a, top = false)
    }
}

@Composable
private fun Half(team: String, l: Lineup?, top: Boolean) {
    Column(Modifier.fillMaxWidth().height(330.dp).padding(horizontal = 12.dp, vertical = 12.dp)) {
        val caption = @Composable {
            Text(
                listOf(team, l?.formation.orEmpty()).filter { it.isNotBlank() }.joinToString("  "),
                Modifier.padding(start = 6.dp), color = GH.Chalk, fontFamily = GH.Display,
                fontSize = 17.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
        }
        if (top) caption()
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) {
            val rows = if (l == null) emptyList() else lines(l)
            // Üstteki takım aşağı hücum eder: hatlar kaleden aşağı, sağ-sol aynalı.
            val shown = if (top) rows.map { it.reversed() } else rows.reversed()
            shown.forEach { row ->
                Row(Modifier.fillMaxWidth()) { row.forEach { PitchPlayer(it, top, Modifier.weight(1f)) } }
            }
        }
        if (!top) caption()
    }
}

@Composable
private fun PitchPlayer(p: LineupPlayer, home: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (home) GH.Chalk else GH.CardYellow),
            contentAlignment = Alignment.Center,
        ) {
            Text(p.number, color = GH.Pitch, fontFamily = GH.Display, fontSize = 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            (if (p.subbedOut) "↓ " else "") + p.name.trim().substringAfterLast(' '),
            color = GH.Chalk, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LineupColumn(team: String, l: Lineup?, modifier: Modifier) {
    Column(
        modifier.clip(PanelShape).background(GH.Surface).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Heading(team, size = 18)
        if (l == null) {
            Text("Açıklanmadı", color = GH.Muted, fontSize = 14.sp)
            return@Column
        }
        l.starters.forEach { PlayerLine(it, starter = true) }
        if (l.subs.isNotEmpty()) {
            Heading("Yedekler", Modifier.padding(top = 6.dp), color = GH.Muted, size = 17)
            l.subs.forEach { PlayerLine(it, starter = false) }
        }
    }
}

@Composable
private fun PlayerLine(p: LineupPlayer, starter: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            p.number, Modifier.width(22.dp), color = GH.Muted, fontFamily = GH.Display,
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
        )
        HSpace(8)
        Text(
            p.name, Modifier.weight(1f), color = if (starter || p.subbedIn) GH.Text else GH.Muted,
            fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        when {
            starter && p.subbedOut -> Text("↓", color = GH.Live, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            !starter && p.subbedIn -> Text("↑", color = GH.Green, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------------------------------------------------------- Form

private val formDay = DateTimeFormatter.ofPattern("d MMM", Locale("tr", "TR"))

private fun androidx.compose.foundation.lazy.LazyListScope.formTab(m: Match, forms: Pair<List<Match>, List<Match>>?) {
    if (forms == null) {
        item { LoadingBlock() }
        return
    }
    if (forms.first.isEmpty() && forms.second.isEmpty()) {
        item { CenterMessage(R.drawable.ic_table, "Form bilgisi yok", "Takımların bu ligdeki son maçları bulunamadı.") }
        return
    }
    item(key = "f_home") { FormBlock(m.home.name, m.home.id, forms.first) }
    item(key = "f_away") { FormBlock(m.away.name, m.away.id, forms.second) }
}

@Composable
private fun FormBlock(team: String, teamId: String, list: List<Match>) {
    Heading(team, Modifier.padding(top = 12.dp, bottom = 8.dp))
    Panel {
        if (list.isEmpty()) Text("Maç bulunamadı", Modifier.padding(14.dp), color = GH.Muted, fontSize = 15.sp)
        list.forEachIndexed { i, g ->
            if (i > 0) HorizontalDivider(color = GH.Line)
            val atHome = g.home.id == teamId
            val other = if (atHome) g.away else g.home
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                ResultBox(g.resultFor(teamId))
                HSpace(10)
                TeamLogo(other.logo, other.name, 22.dp)
                HSpace(8)
                Column(Modifier.weight(1f)) {
                    Text(other.name, color = GH.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        g.kickoff.atZone(ZoneId.systemDefault()).format(formDay) + if (atHome) ", içeride" else ", deplasmanda",
                        color = GH.Muted, fontSize = 13.sp,
                    )
                }
                Text(g.scoreText, color = GH.Text, fontFamily = GH.Display, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
