
// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için düzenlenmiştir.

package com.keyiflerolsun

import android.util.Base64
import android.util.Log
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.network.CloudflareKiller
import com.lagradost.cloudstream3.utils.StringUtils.decodeUri
import okhttp3.Interceptor
import okhttp3.Response

class DiziBox : MainAPI() {

    override var mainUrl = "https://www.dizibox.live"
    override var name = "DiziBox"
    override val hasMainPage = true
    override var lang = "tr"
    override val hasQuickSearch = false
    override val supportedTypes = setOf(TvType.TvSeries)

    // Cloudflare ayarları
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

    private fun getRequest(url: String) = app.get(
        url,
        cookies = requestCookies,
        interceptor = interceptor
    )

    class CloudflareInterceptor(
        private val cloudflareKiller: CloudflareKiller
    ) : Interceptor {

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val response = chain.proceed(request)

            val doc = Jsoup.parse(
                response.peekBody(1024 * 1024).string()
            )

            if (
                doc.text().contains(
                    "Güvenlik taramasından geçiriliyorsunuz. Lütfen bekleyiniz.."
                )
            ) {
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

        val url = request.data.replace("SAYFA", page.toString())
        val document = getRequest(url).document

        val home = document
            .select("article.detailed-article")
            .mapNotNull { it.toMainPageResult() }

        return newHomePageResponse(request.name, home)
    }

    private fun Element.toMainPageResult(): SearchResponse? {

        val title = selectFirst("h3 a")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val href = fixUrlNull(
            selectFirst("h3 a")?.attr("href")
        ) ?: return null

        val posterUrl = fixUrlNull(
            selectFirst("img")?.let {
                it.attr("data-src").ifBlank { it.attr("src") }
            }
        )

        return newTvSeriesSearchResponse(
            title,
            href,
            TvType.TvSeries
        ) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {

        val document = getRequest(
            "${mainUrl}/?s=${query}"
        ).document

        return document
            .select("article.detailed-article")
            .mapNotNull { it.toMainPageResult() }
    }

    override suspend fun quickSearch(
        query: String
    ): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse? {

        val document = getRequest(url).document

        val title = document
            .selectFirst("div.tv-overview h1 a")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val poster = fixUrlNull(
            document.selectFirst("div.tv-overview figure img")
                ?.let {
                    it.attr("data-src").ifBlank { it.attr("src") }
                }
        )

        val description = document
            .selectFirst("div.tv-story p")
            ?.text()
            ?.trim()

        val year = document
            .selectFirst("a[href*='/yil/']")
            ?.text()
            ?.trim()
            ?.toIntOrNull()

        val tags = document
            .select("a[href*='/tur/']")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }

        val rating = document
            .selectFirst("span.label-imdb b")
            ?.text()
            ?.trim()
            ?.toRatingInt()

        val actors = document
            .select("a[href*='/oyuncu/']")
            .mapNotNull {
                it.text().trim().takeIf { actorName ->
                    actorName.isNotBlank()
                }?.let { actorName ->
                    Actor(actorName)
                }
            }

        val trailer = document
            .selectFirst("div.tv-overview iframe")
            ?.attr("src")
            ?.takeIf { it.isNotBlank() }
            ?.let { fixUrlNull(it) }

        val episodeList = mutableListOf<Episode>()

        document.select("div#seasons-list a").forEach { seasonElement ->

            val epUrl = fixUrlNull(
                seasonElement.attr("href")
            ) ?: return@forEach

            val epDoc = getRequest(epUrl).document

            epDoc.select("article.grid-box").forEach ep@ { epElem ->

                val epTitle = epElem
                    .selectFirst("div.post-title a")
                    ?.text()
                    ?.trim()
                    ?: return@ep

                val epHref = fixUrlNull(
                    epElem.selectFirst("div.post-title a")
                        ?.attr("href")
                ) ?: return@ep

                val epSeason = Regex(
                    """(\d+)\. ?Sezon"""
                ).find(epTitle)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull() ?: 1

                val epEpisode = Regex(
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
            this.rating = rating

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

        // Not: Player iframe çözümleme işlemi güvenli ve desteklenen
        // extractor mekanizmaları üzerinden yapılmalıdır.
        val fixedIframe = fixUrlNull(iframe) ?: return false

        if (fixedIframe.isBlank()) return false

        Log.d("DZBX", "Player iframe bulundu: $fixedIframe")

        loadExtractor(
            fixedIframe,
            "${mainUrl}/",
            subtitleCallback,
            callback
        )

        return true
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {

        Log.d("DZBX", "data » $data")

        val document = getRequest(data).document

        val iframe = fixUrlNull(
            document.selectFirst("div#video-area iframe")
                ?.attr("src")
        ) ?: return false

        Log.d("DZBX", "iframe » $iframe")

        val loaded = mutableSetOf<String>()
        var success = false

        if (iframe !in loaded) {
            loaded.add(iframe)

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

            val altLink = fixUrlNull(
                it.attr("value")
            ) ?: return@forEach

            if (altLink in loaded) return@forEach

            loaded.add(altLink)

            val subDoc = getRequest(altLink).document

            val subIframe = fixUrlNull(
                subDoc.selectFirst("div#video-area iframe")
                    ?.attr("src")
            ) ?: return@forEach

            if (subIframe in loaded) return@forEach

            loaded.add(subIframe)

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
        }

        return success
    }
}
