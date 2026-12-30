
// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için düzenlenmiştir.

package com.keyiflerolsun

import android.util.Log
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.LoadResponse.Companion.addScore
import com.lagradost.cloudstream3.network.CloudflareKiller
import okhttp3.Interceptor
import okhttp3.Response

class DiziBox : MainAPI() {

    override var mainUrl = "https://www.dizibox.live"
    override var name = "DiziBox"
    override val hasMainPage = true
    override var lang = "tr"
    override val hasQuickSearch = false
    override val supportedTypes = setOf(TvType.TvSeries)

    override var sequentialMainPage = true
    override var sequentialMainPageDelay = 50L
    override var sequentialMainPageScrollDelay = 50L

    private val cloudflareKiller by lazy {
        CloudflareKiller()
    }

    private val interceptor by lazy {
        CloudflareInterceptor(cloudflareKiller)
    }

    private val requestCookies = mapOf(
        "LockUser" to "true",
        "isTrustedUser" to "true",
        "dbxu" to "1722403730363"
    )

    private fun absoluteUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return fixUrl(url)
    }

    private suspend fun getRequest(url: String) = app.get(
        url,
        cookies = requestCookies,
        interceptor = interceptor
    )

    class CloudflareInterceptor(
        private val cloudflareKiller: CloudflareKiller
    ) : Interceptor {

        override fun intercept(chain: Interceptor.Chain): Response {
            val response = chain.proceed(chain.request())

            val doc = Jsoup.parse(
                response.peekBody(1024 * 1024).string()
            )

            if (
                doc.text().contains(
                    "Güvenlik taramasından geçiriliyorsunuz. Lütfen bekleyiniz.."
                )
            ) {
                response.close()
                return cloudflareKiller.intercept(chain)
            }

            return response
        }
    }

    override val mainPage = mainPageOf(
        "${mainUrl}/dizi-arsivi/page/SAYFA/?ulke[]=turkiye&yil=&imdb" to "Yerli",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=aile&yil&imdb" to "Aile",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=aksiyon&yil&imdb" to "Aksiyon",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=animasyon&yil&imdb" to "Animasyon",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=belgesel&yil&imdb" to "Belgesel",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=bilimkurgu&yil&imdb" to "Bilimkurgu",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=biyografi&yil&imdb" to "Biyografi",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=dram&yil&imdb" to "Dram",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=drama&yil&imdb" to "Drama",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=fantastik&yil&imdb" to "Fantastik",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=gerilim&yil&imdb" to "Gerilim",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=gizem&yil&imdb" to "Gizem",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=komedi&yil&imdb" to "Komedi",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=korku&yil&imdb" to "Korku",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=macera&yil&imdb" to "Macera",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=muzik&yil&imdb" to "Müzik",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=muzikal&yil&imdb" to "Müzikal",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=reality-tv&yil&imdb" to "Reality TV",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=romantik&yil&imdb" to "Romantik",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=savas&yil&imdb" to "Savaş",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=spor&yil&imdb" to "Spor",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=suc&yil&imdb" to "Suç",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=tarih&yil&imdb" to "Tarih",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=western&yil&imdb" to "Western",
        "${mainUrl}/dizi-arsivi/page/SAYFA/?tur[0]=yarisma&yil&imdb" to "Yarışma"
    )

    override suspend fun getMainPage(
        page: Int,
        request: MainPageRequest
    ): HomePageResponse {

        val url: String = request.data.replace(
            "SAYFA",
            page.toString()
        )

        val document = getRequest(url).document

        val home: List<SearchResponse> = document
            .select("article.detailed-article")
            .mapNotNull { element ->
                element.toMainPageResult()
            }

        return newHomePageResponse(request.name, home)
    }

    private fun Element.toMainPageResult(): SearchResponse? {

        val title: String = this.selectFirst("h3 a")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val rawHref: String? = this.selectFirst("h3 a")
            ?.attr("href")

        val href: String = rawHref?.let {
            fixUrl(it)
        } ?: return null

        val rawPoster: String? = this.selectFirst("img")?.let {
            it.attr("data-src").ifBlank {
                it.attr("src")
            }
        }

        val posterUrl: String? = rawPoster?.let {
            if (it.isNotBlank()) fixUrl(it) else null
        }

        return newTvSeriesSearchResponse(
            title,
            href,
            TvType.TvSeries
        ) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun search(
        query: String
    ): List<SearchResponse> {

        val document = getRequest(
            "${mainUrl}/?s=${query}"
        ).document

        return document
            .select("article.detailed-article")
            .mapNotNull { element ->
                element.toMainPageResult()
            }
    }

    override suspend fun quickSearch(
        query: String
    ): List<SearchResponse> = search(query)

    override suspend fun load(
        url: String
    ): LoadResponse? {

        val document = getRequest(url).document

        val title: String = document
            .selectFirst("div.tv-overview h1 a")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val rawPoster: String? = document
            .selectFirst("div.tv-overview figure img")
            ?.let {
                it.attr("data-src").ifBlank {
                    it.attr("src")
                }
            }

        val poster: String? = rawPoster?.let {
            if (it.isNotBlank()) fixUrl(it) else null
        }

        val description: String? = document
            .selectFirst("div.tv-story p")
            ?.text()
            ?.trim()

        val year: Int? = document
            .selectFirst("a[href*='/yil/']")
            ?.text()
            ?.trim()
            ?.toIntOrNull()

        val tags: List<String> = document
            .select("a[href*='/tur/']")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }

        val scoreText: String? = document
            .selectFirst("span.label-imdb b")
            ?.text()
            ?.trim()

        val actors: List<Actor> = document
            .select("a[href*='/oyuncu/']")
            .mapNotNull { element ->
                val actorName: String = element.text().trim()

                if (actorName.isBlank()) {
                    null
                } else {
                    Actor(actorName)
                }
            }

        val rawTrailer: String? = document
            .selectFirst("div.tv-overview iframe")
            ?.attr("src")

        val trailer: String? = rawTrailer?.let {
            if (it.isNotBlank()) fixUrl(it) else null
        }

        val episodeList = mutableListOf<Episode>()

        document.select("div#seasons-list a").forEach { seasonElement ->

            // Nullable tipi açıkça tanımlandı.
            val rawEpUrl: String? = seasonElement.attr("href")

            val epUrl: String = rawEpUrl?.let {
                if (it.isNotBlank()) fixUrl(it) else null
            } ?: return@forEach

            val epDoc = getRequest(epUrl).document

            epDoc.select("article.grid-box").forEach ep@ { epElem ->

                val epTitle: String = epElem
                    .selectFirst("div.post-title a")
                    ?.text()
                    ?.trim()
                    ?: return@ep

                // Nullable tipi açıkça tanımlandı.
                val rawEpHref: String? = epElem
                    .selectFirst("div.post-title a")
                    ?.attr("href")

                val epHref: String = rawEpHref?.let {
                    if (it.isNotBlank()) fixUrl(it) else null
                } ?: return@ep

                val epSeason: Int = Regex(
                    """(\d+)\. ?Sezon"""
                ).find(epTitle)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull() ?: 1

                val epEpisode: Int? = Regex(
                    """(\d+)\. ?Bölüm"""
                ).find(epTitle)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()

                episodeList.add(
                    newEpisode(epHref) {
                        this.name = epTitle
                        this.season = epSeason
                        this.episode = epEpisode
                    }
                )
            }
        }

        return newTvSeriesLoadResponse(
            title,
            url,
            TvType.TvSeries,
            episodeList
        ) {
            this.posterUrl = poster
            this.plot = description
            this.year = year
            this.tags = tags

            addScore(scoreText)
            addActors(actors)

            if (trailer != null) {
                addTrailer(trailer)
            }
        }
    }

    private suspend fun iframeDecode(
        data: String,
        iframe: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {

        val fixedIframe: String = absoluteUrl(iframe)
            ?: return false

        if (fixedIframe.isBlank()) return false

        Log.d("DZBX", "Player iframe » $fixedIframe")

        return try {
            loadExtractor(
                fixedIframe,
                "${mainUrl}/",
                subtitleCallback,
                callback
            )
            true
        } catch (e: Exception) {
            Log.e(
                "DZBX",
                "Extractor hatası: ${e.message}"
            )
            false
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {

        Log.d("DZBX", "data » $data")

        val document = getRequest(data).document

        val rawIframe: String? = document
            .selectFirst("div#video-area iframe")
            ?.attr("src")

        val iframe: String = rawIframe?.let {
            if (it.isNotBlank()) fixUrl(it) else null
        } ?: return false

        Log.d("DZBX", "Ana iframe » $iframe")

        val loaded = mutableSetOf<String>()
        var success = false

        if (loaded.add(iframe)) {
            if (
                iframeDecode(
                    data,
                    iframe,
                    subtitleCallback,
                    callback
                )
            ) {
                success = true
            }
        }

        document.select("div.video-toolbar option[value]").forEach {

            val rawAltLink: String? = it.attr("value")

            val altLink: String = rawAltLink?.let {
                if (it.isNotBlank()) fixUrl(it) else null
            } ?: return@forEach

            if (!loaded.add(altLink)) return@forEach

            try {
                val subDoc = getRequest(altLink).document

                val rawSubIframe: String? = subDoc
                    .selectFirst("div#video-area iframe")
                    ?.attr("src")

                val subIframe: String = rawSubIframe?.let {
                    if (it.isNotBlank()) fixUrl(it) else null
                } ?: return@forEach

                if (!loaded.add(subIframe)) return@forEach

                Log.d("DZBX", "Alternatif iframe » $subIframe")

                if (
                    iframeDecode(
                        data,
                        subIframe,
                        subtitleCallback,
                        callback
                    )
                ) {
                    success = true
                }

            } catch (e: Exception) {
                Log.e(
                    "DZBX",
                    "Alternatif player hatası: ${e.message}"
                )
            }
        }

        return success
    }
}
