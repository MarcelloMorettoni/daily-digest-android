package com.dailydigest.edge.data

/**
 * Default categories and sources, ported from the server project's `config.json`.
 * Kept lean for edge inference (fewer feeds enabled by default than the server).
 */

val DEFAULT_CATEGORIES: List<Category> = listOf(
    Category(
        id = "tech",
        name = "Technology",
        guidance = "AI, software, hardware, cybersecurity, major product and platform news, science with tech impact.",
    ),
    Category(
        id = "geo",
        name = "Geopolitics",
        guidance = "Conflicts, diplomacy, elections, alliances, sanctions, energy, and global power shifts.",
    ),
    Category(
        id = "eu",
        name = "European Union",
        guidance = "Breaking EU news: policy, regulation, the Commission, Parliament, Council, member-state friction, and EU-level decisions.",
    ),
    Category(
        id = "markets",
        name = "Markets & Economics",
        guidance = "Equity, bond, currency and commodity markets; central-bank decisions and rates; inflation, growth and jobs data; major earnings and deals. Note the 'so what' for investors, not minute-by-minute ticks.",
    ),
)

val DEFAULT_RSS_SOURCES: List<RssSource> = listOf(
    // Technology
    RssSource("ars", "Ars Technica", "https://feeds.arstechnica.com/arstechnica/index", "tech"),
    RssSource("verge", "The Verge", "https://www.theverge.com/rss/index.xml", "tech"),
    RssSource("hn", "Hacker News (front page)", "https://hnrss.org/frontpage", "tech"),
    RssSource("mittr", "MIT Technology Review", "https://www.technologyreview.com/feed/", "tech", enabled = false),
    // Geopolitics
    RssSource("bbc", "BBC World", "https://feeds.bbci.co.uk/news/world/rss.xml", "geo"),
    RssSource("aje", "Al Jazeera", "https://www.aljazeera.com/xml/rss/all.xml", "geo"),
    RssSource("fp", "Foreign Policy", "https://foreignpolicy.com/feed/", "geo", enabled = false),
    // European Union
    RssSource("euractiv", "EURACTIV", "https://www.euractiv.com/feed/", "eu"),
    RssSource("politico-eu", "Politico Europe", "https://www.politico.eu/feed/", "eu"),
    // Markets & Economics
    RssSource("wsj-markets", "WSJ — Markets", "https://feeds.a.dj.com/rss/RSSMarketsMain.xml", "markets"),
    RssSource("marketwatch", "MarketWatch — Top Stories", "http://feeds.marketwatch.com/marketwatch/topstories/", "markets"),
    RssSource("cnbc-econ", "CNBC — Economy", "https://www.cnbc.com/id/20910258/device/rss/rss.html", "markets"),
    RssSource("fed", "Federal Reserve — Press Releases", "https://www.federalreserve.gov/feeds/press_all.xml", "markets", enabled = false),
)
