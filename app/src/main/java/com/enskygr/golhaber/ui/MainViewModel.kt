package com.enskygr.golhaber.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.enskygr.golhaber.data.DetailRepository
import com.enskygr.golhaber.data.League
import com.enskygr.golhaber.data.Leaders
import com.enskygr.golhaber.data.LeadersRepository
import com.enskygr.golhaber.data.Leagues
import com.enskygr.golhaber.data.MatchDetail
import com.enskygr.golhaber.data.StandingGroup
import com.enskygr.golhaber.data.StandingsRepository
import com.enskygr.golhaber.data.Match
import com.enskygr.golhaber.data.MatchState
import com.enskygr.golhaber.data.NewsItem
import com.enskygr.golhaber.data.NewsRepository
import com.enskygr.golhaber.data.NewsTopic
import com.enskygr.golhaber.data.NewsTopics
import com.enskygr.golhaber.data.Prefs
import com.enskygr.golhaber.data.ScoreRepository
import com.enskygr.golhaber.data.StandingRow
import com.enskygr.golhaber.data.TeamPage
import com.enskygr.golhaber.data.TeamRef
import com.enskygr.golhaber.data.TeamRepository
import com.enskygr.golhaber.data.norm
import com.enskygr.golhaber.data.teamMatches
import com.enskygr.golhaber.notify.Notifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)

    // --- Skorlar
    var dayOffset by mutableIntStateOf(0)
        private set
    var selectedLeague by mutableStateOf<String?>(null)
    var matches by mutableStateOf<List<Match>>(emptyList())
        private set
    var scoresLoading by mutableStateOf(false)
        private set
    var scoresError by mutableStateOf<String?>(null)
        private set

    var liveOnly by mutableStateOf(false)

    // --- Haberler
    /** Boş değilse konu yerine bu arama gösterilir. */
    var newsQuery by mutableStateOf("")
        private set
    var showSaved by mutableStateOf(false)
        private set
    var savedNews by mutableStateOf(prefs.savedNews)
        private set
    var topic by mutableStateOf(NewsTopics.all.first())
        private set
    var news by mutableStateOf<List<NewsItem>>(emptyList())
        private set
    var newsLoading by mutableStateOf(false)
        private set
    var newsError by mutableStateOf<String?>(null)
        private set

    // --- Puan durumu & gol krallığı
    var tableLeague by mutableStateOf(Leagues.byCode(prefs.tableLeague) ?: Leagues.all.first())
        private set
    /** 0 = puan tablosu, 1 = gol krallığı */
    var tableMode by mutableIntStateOf(0)
        private set
    var standings by mutableStateOf<List<StandingGroup>>(emptyList())
        private set
    var standingsLoading by mutableStateOf(false)
        private set
    var standingsError by mutableStateOf<String?>(null)
        private set
    var leaders by mutableStateOf<Leaders?>(null)
        private set
    var leadersLoading by mutableStateOf(false)
        private set
    var leadersError by mutableStateOf<String?>(null)
        private set

    // --- Takımım
    var teamRefs by mutableStateOf(prefs.teamRefs)
        private set
    var selectedTeam by mutableStateOf<String?>(null)
        private set
    var teamPage by mutableStateOf<TeamPage?>(null)
        private set
    var teamLoading by mutableStateOf(false)
        private set
    var teamError by mutableStateOf<String?>(null)
        private set

    // --- Takım seçici
    var pickerLeague by mutableStateOf(Leagues.all.first())
        private set
    var pickerRows by mutableStateOf<List<StandingRow>>(emptyList())
        private set
    var pickerLoading by mutableStateOf(false)
        private set

    // --- Açık sayfalar
    var settingsOpen by mutableStateOf(false)
    var pickerOpen by mutableStateOf(false)
    var tab by mutableIntStateOf(0)

    // --- Maç detayı
    /** İki takımın son maçları: ev sahibi, deplasman. */
    var forms by mutableStateOf<Pair<List<Match>, List<Match>>?>(null)
        private set
    var formsLoading by mutableStateOf(false)
        private set
    var openMatchId by mutableStateOf<String?>(null)
        private set
    private var openMatchSnapshot: Match? = null
    var detail by mutableStateOf<MatchDetail?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailError by mutableStateOf<String?>(null)
        private set

    // --- Ayarlar (Compose için durum kopyaları)
    var theme by mutableIntStateOf(prefs.theme)
        private set
    var goalMode by mutableIntStateOf(prefs.goalMode)
        private set
    var notifyTransfer by mutableStateOf(prefs.notifyTransfer)
        private set
    var notifyFinal by mutableStateOf(prefs.notifyFinal)
        private set
    var sound by mutableStateOf(prefs.sound)
        private set
    var favoriteTeams by mutableStateOf(prefs.favoriteTeams)
        private set
    var followed by mutableStateOf(prefs.followedMatches)
        private set
    var leagues by mutableStateOf(prefs.leagues)
        private set
    var notifPermission by mutableStateOf(Notifier.canNotify(app))
        private set

    private var scoresJob: Job? = null
    private var newsJob: Job? = null
    private var standingsJob: Job? = null
    private var leadersJob: Job? = null
    private var detailJob: Job? = null
    private var teamJob: Job? = null
    private var pickerJob: Job? = null
    private var formsJob: Job? = null

    init {
        refreshScores()
        refreshNews()
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                val soon = Instant.now().plusSeconds(60)
                val active = matches.any { it.isLive || (it.state == MatchState.PRE && it.kickoff < soon) }
                if (dayOffset == 0 && active) refreshScores(silent = true)
            }
        }
    }

    val date: LocalDate get() = LocalDate.now().plusDays(dayOffset.toLong())

    fun visibleMatches(): List<Match> {
        val sel = selectedLeague
        return matches.filter { (sel == null || it.league.code == sel) && (!liveOnly || it.isLive) }
    }

    fun isFavorite(m: Match) = teamMatches(m.home.name, favoriteTeams) || teamMatches(m.away.name, favoriteTeams)

    /** En üstte büyük gösterilecek maç: favorinin maçı, yoksa canlı bir maç. */
    fun featuredMatch(): Match? {
        if (selectedLeague != null || liveOnly) return null
        val favs = matches.filter { isFavorite(it) && it.state != MatchState.CANCELLED }
        return favs.firstOrNull { it.isLive }
            ?: favs.firstOrNull { it.state == MatchState.PRE }
            ?: favs.firstOrNull()
            ?: matches.firstOrNull { it.isLive }
    }

    fun setDay(offset: Int) {
        if (offset == dayOffset) return
        dayOffset = offset
        matches = emptyList()
        refreshScores()
    }

    fun refreshScores(silent: Boolean = false) {
        scoresJob?.cancel()
        scoresJob = viewModelScope.launch {
            if (!silent) scoresLoading = true
            try {
                matches = ScoreRepository.fetch(prefs.enabledLeagues(), date)
                scoresError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silent) scoresError = "Skorlar yüklenemedi. İnternet bağlantını kontrol et."
            } finally {
                if (isActive) scoresLoading = false
            }
        }
    }

    fun selectTopic(t: NewsTopic) {
        if (t == topic && newsQuery.isBlank() && !showSaved) return
        topic = t
        newsQuery = ""
        showSaved = false
        news = emptyList()
        refreshNews()
    }

    fun searchNews(q: String) {
        val s = q.trim()
        if (s.isEmpty()) return selectTopic(topic)
        newsQuery = s
        showSaved = false
        news = emptyList()
        refreshNews()
    }

    fun openSaved() { showSaved = true; newsQuery = "" }

    fun toggleSaved(n: NewsItem) {
        savedNews = if (savedNews.any { it.link == n.link }) savedNews.filterNot { it.link == n.link } else listOf(n) + savedNews
        prefs.savedNews = savedNews
    }

    /** Hazır konular, başta favori takımlar. */
    fun newsTopics(): List<NewsTopic> {
        val favs = favoriteTeams.sorted().map { NewsTopic(it, "$it transfer") }
        return NewsTopics.all.take(1) + favs + NewsTopics.all.drop(1).filter { t -> favs.none { it.label == t.label } }
    }

    fun refreshNews() {
        newsJob?.cancel()
        val q = newsQuery.ifBlank { topic.query }
        newsJob = viewModelScope.launch {
            newsLoading = true
            try {
                news = NewsRepository.fetch(q).take(60)
                newsError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                newsError = "Haberler yüklenemedi. İnternet bağlantını kontrol et."
            } finally {
                if (isActive) newsLoading = false
            }
        }
    }

    // ---------------- Puan durumu

    /** Puan sekmesi ilk açıldığında ya da lig/mod değişince çağrılır. */
    fun ensureTable() {
        if (tableMode == 0 && standings.isEmpty() && !standingsLoading) refreshStandings()
        if (tableMode == 1 && leaders == null && !leadersLoading) refreshLeaders()
    }

    fun selectTableLeague(lg: League) {
        if (lg == tableLeague) return
        tableLeague = lg
        prefs.tableLeague = lg.code
        standings = emptyList(); standingsError = null
        leaders = null; leadersError = null
        standingsJob?.cancel(); leadersJob?.cancel()
        standingsLoading = false; leadersLoading = false
        ensureTable()
    }

    fun selectTableMode(mode: Int) {
        tableMode = mode
        ensureTable()
    }

    fun refreshStandings() {
        standingsJob?.cancel()
        val lg = tableLeague
        standingsJob = viewModelScope.launch {
            standingsLoading = true
            try {
                standings = StandingsRepository.fetch(lg)
                standingsError = if (standings.isEmpty()) "Bu lig için puan durumu henüz yayınlanmadı." else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                standingsError = "Puan durumu yüklenemedi. İnternet bağlantını kontrol et."
            } finally {
                if (isActive) standingsLoading = false
            }
        }
    }

    fun refreshLeaders() {
        leadersJob?.cancel()
        val lg = tableLeague
        leadersJob = viewModelScope.launch {
            leadersLoading = true
            try {
                val l = LeadersRepository.fetch(lg)
                leaders = l
                leadersError = if (l.scorers.isEmpty()) "Bu sezon henüz gol listesi oluşmadı." else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                leadersError = "Gol krallığı yüklenemedi. İnternet bağlantını kontrol et."
            } finally {
                if (isActive) leadersLoading = false
            }
        }
    }

    // ---------------- Takımım

    fun ensureTeam() {
        val names = favoriteTeams.sorted()
        if (names.isEmpty()) { selectedTeam = null; teamPage = null; return }
        val cur = selectedTeam
        if (cur == null || cur !in names) selectTeam(names.first())
        else if (teamPage == null && !teamLoading) refreshTeam()
    }

    fun selectTeam(name: String) {
        if (name == selectedTeam && teamPage != null) return
        selectedTeam = name
        teamPage = null
        refreshTeam()
    }

    fun refreshTeam() {
        val name = selectedTeam ?: return
        teamJob?.cancel()
        teamJob = viewModelScope.launch {
            teamLoading = true
            teamError = null
            try {
                val ref = teamRefs[name] ?: TeamRepository.resolve(name)?.also { saveRef(name, it) }
                if (ref == null) {
                    teamError = "$name bulunamadı. Takımı listeden çıkarıp yeniden eklemeyi dene."
                } else {
                    val lg = Leagues.byCode(ref.league) ?: Leagues.all.first()
                    val schedule = TeamRepository.schedule(ref.league, ref.id)
                    val row = runCatching { StandingsRepository.fetch(lg) }.getOrNull()
                        ?.flatMap { it.rows }?.firstOrNull { it.teamId == ref.id }
                    teamPage = TeamPage(ref, schedule, row, lg.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                teamError = "Takım bilgileri yüklenemedi. İnternet bağlantını kontrol et."
            } finally {
                if (isActive) teamLoading = false
            }
        }
    }

    private fun saveRef(name: String, ref: TeamRef) {
        teamRefs = teamRefs + (name to ref)
        prefs.teamRefs = teamRefs
    }

    fun openPicker() {
        pickerOpen = true
        if (pickerRows.isEmpty()) selectPickerLeague(pickerLeague)
    }

    fun closePicker() {
        pickerOpen = false
        ensureTeam()
    }

    fun selectPickerLeague(lg: League) {
        pickerLeague = lg
        pickerRows = emptyList()
        pickerJob?.cancel()
        pickerJob = viewModelScope.launch {
            pickerLoading = true
            try {
                pickerRows = StandingsRepository.fetch(lg).flatMap { it.rows }.distinctBy { it.teamId }.sortedBy { it.team.norm() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                if (isActive) pickerLoading = false
            }
        }
    }

    // ---------------- Maç detayı

    /** "Form" sekmesi açılınca iki takımın son maçlarını getirir. */
    fun ensureForms() {
        val m = currentMatch ?: return
        if (forms != null || formsLoading) return
        formsJob = viewModelScope.launch {
            formsLoading = true
            try {
                val h = async { last5(m, m.home.id) }
                val a = async { last5(m, m.away.id) }
                forms = h.await() to a.await()
            } finally {
                if (isActive) formsLoading = false
            }
        }
    }

    private suspend fun last5(m: Match, teamId: String): List<Match> = try {
        TeamRepository.schedule(m.league.code, teamId, withEurope = false)
            .past.filter { it.id != m.id && it.kickoff < m.kickoff }.take(5)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /** Açık maçın en güncel hali: skor listesi yenilendikçe değişir. */
    val currentMatch: Match?
        get() {
            val id = openMatchId ?: return null
            return matches.firstOrNull { it.id == id } ?: openMatchSnapshot
        }

    fun openMatch(m: Match) {
        openMatchId = m.id
        openMatchSnapshot = m
        detail = null
        detailError = null
        formsJob?.cancel()
        forms = null
        formsLoading = false
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            var first = true
            while (true) {
                val cur = currentMatch ?: break
                if (first) detailLoading = true
                try {
                    detail = DetailRepository.fetch(cur.league, cur.id, live = cur.isLive)
                    detailError = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (first) detailError = "Maç ayrıntıları yüklenemedi."
                } finally {
                    if (isActive) detailLoading = false
                }
                first = false
                if (!cur.isLive) break
                delay(30_000)
            }
        }
    }

    fun closeMatch() {
        detailJob?.cancel()
        formsJob?.cancel()
        forms = null
        formsLoading = false
        detailLoading = false
        openMatchId = null
        openMatchSnapshot = null
        detail = null
    }

    fun retryDetail() { currentMatch?.let { openMatch(it) } }

    fun toggleFollow(m: Match) {
        val s = followed.toMutableSet()
        if (!s.add(m.id)) s.remove(m.id)
        followed = s; prefs.followedMatches = s
        if (goalMode == GoalMode_OFF) updateGoalMode(1)
    }

    fun updateGoalMode(v: Int) { goalMode = v; prefs.goalMode = v }
    fun updateNotifyTransfer(v: Boolean) { notifyTransfer = v; prefs.notifyTransfer = v }
    fun updateNotifyFinal(v: Boolean) { notifyFinal = v; prefs.notifyFinal = v }
    fun updateSound(v: String) { sound = v; prefs.sound = v }

    /** Takımı favorilere ekler ya da (hangi adla eklenmiş olursa olsun) çıkarır. */
    fun toggleTeam(r: StandingRow, lg: League) {
        if (teamMatches(r.team, favoriteTeams)) {
            favoriteTeams.filter { teamMatches(r.team, listOf(it)) }.forEach { removeTeam(it) }
        } else {
            favoriteTeams = favoriteTeams + r.team
            prefs.favoriteTeams = favoriteTeams
            // Avrupa kupasından seçilirse kendi ligi sonradan bulunur.
            if (!lg.code.startsWith("uefa.")) saveRef(r.team, TeamRef(r.teamId, r.team, lg.code, r.logo))
        }
    }

    fun removeTeam(name: String) {
        favoriteTeams = favoriteTeams - name
        prefs.favoriteTeams = favoriteTeams
        teamRefs = teamRefs - name
        prefs.teamRefs = teamRefs
    }

    fun updateTheme(v: Int) { theme = v; prefs.theme = v }

    fun toggleLeague(code: String) {
        val s = leagues.toMutableSet()
        if (!s.add(code)) s.remove(code)
        if (s.isEmpty()) return
        leagues = s; prefs.leagues = s
        if (selectedLeague != null && selectedLeague !in s) selectedLeague = null
        refreshScores()
    }

    fun refreshPermission() { notifPermission = Notifier.canNotify(getApplication()) }

    fun enabledLeagueList() = Leagues.all.filter { it.code in leagues }

    private companion object {
        const val GoalMode_OFF = 0
    }
}
