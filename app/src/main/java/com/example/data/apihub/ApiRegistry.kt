package com.example.data.apihub

import java.net.URLEncoder

/**
 * Curated API Registry sourced directly from https://github.com/public-apis/public-apis.
 * Includes direct No-Auth integrations and Key-Authenticated integrations configured
 * exclusively by the user via the secure local credential vault (never hardcoded).
 */
object ApiRegistry {

    val catalog: List<ApiCatalogEntry> = listOf(
        // --- WEATHER ---
        ApiCatalogEntry(
            id = "open_meteo",
            name = "Open-Meteo Forecast",
            category = ApiCategory.WEATHER,
            description = "Open-source global weather forecast & current temperature API with zero auth.",
            docsUrl = "https://open-meteo.com/en/docs",
            baseUrl = "https://api.open-meteo.com/v1/forecast",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Fair-use non-commercial limit (~10,000 requests/day)",
            pricingAndFreeTier = "Free for non-commercial use; no API key required",
            privacyNotes = "Coordinates sent in query string; no account tracking",
            keywords = listOf("weather", "temperature", "forecast", "rain", "wind", "climate"),
            sampleQuery = "Mumbai",
        ),
        ApiCatalogEntry(
            id = "openweathermap",
            name = "OpenWeatherMap Current",
            category = ApiCategory.WEATHER,
            description = "Current city weather, pressure, humidity & conditions (requires user API key).",
            docsUrl = "https://openweathermap.org/api",
            baseUrl = "https://api.openweathermap.org/data/2.5/weather",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = "appid",
            corsInfo = "Unknown",
            rateLimitPerMinute = 30,
            rateLimitNotes = "60 calls/minute, 1,000,000 calls/month on Free tier",
            pricingAndFreeTier = "Free tier with user-supplied API key",
            privacyNotes = "Key stored locally in DataStore Vault and never logged",
            keywords = listOf("openweathermap", "weather", "forecast", "city weather"),
            sampleQuery = "Mumbai",
        ),

        // --- SPACE ---
        ApiCatalogEntry(
            id = "spaceflight_news",
            name = "Spaceflight News API v4",
            category = ApiCategory.SPACE,
            description = "Real-time spaceflight, NASA/ISRO/SpaceX missions, Mars & orbital news.",
            docsUrl = "https://api.spaceflightnewsapi.net/v4/docs/",
            baseUrl = "https://api.spaceflightnewsapi.net/v4/articles/",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Public rate limit applies cleanly with standard HTTP caching",
            pricingAndFreeTier = "Free open public API",
            privacyNotes = "Read-only public aerospace news feed",
            keywords = listOf("space", "mars", "nasa", "isro", "rocket", "orbit", "astronomy"),
            sampleQuery = "Mars",
        ),
        ApiCatalogEntry(
            id = "sunrise_sunset",
            name = "Sunrise and Sunset",
            category = ApiCategory.SPACE,
            description = "Solar noon, sunrise, sunset & twilight times for any city/coordinates.",
            docsUrl = "https://sunrise-sunset.org/api",
            baseUrl = "https://api.sunrise-sunset.org/json",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "No",
            rateLimitPerMinute = 25,
            rateLimitNotes = "Fair public usage; attribution recommended",
            pricingAndFreeTier = "100% Free public endpoint",
            privacyNotes = "Only latitude/longitude sent",
            keywords = listOf("sunrise", "sunset", "solar", "twilight", "daylight"),
            sampleQuery = "New Delhi",
        ),
        ApiCatalogEntry(
            id = "nasa_apod",
            name = "NASA APOD",
            category = ApiCategory.SPACE,
            description = "NASA Astronomy Picture of the Day & astrophysics notes (user NASA key required).",
            docsUrl = "https://api.nasa.gov/",
            baseUrl = "https://api.nasa.gov/planetary/apod",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = "api_key",
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "1,000 requests/hour with personal api.nasa.gov key",
            pricingAndFreeTier = "Free NASA Open APIs key from api.nasa.gov",
            privacyNotes = "Key stored locally in DataStore Vault",
            keywords = listOf("nasa apod", "astronomy picture", "nebula", "cosmos"),
            sampleQuery = "today",
        ),

        // --- BOOKS ---
        ApiCatalogEntry(
            id = "open_library",
            name = "Open Library Search",
            category = ApiCategory.BOOKS,
            description = "Search millions of books, authors, ISBNs, and publication years.",
            docsUrl = "https://openlibrary.org/developers/api",
            baseUrl = "https://openlibrary.org/search.json",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "Respectful rate limit (~100 req / 5 min)",
            pricingAndFreeTier = "Free Internet Archive open API",
            privacyNotes = "Public bibliographic catalog queries only",
            keywords = listOf("book", "books", "novel", "author", "isbn", "literature", "read"),
            sampleQuery = "Clean Architecture",
        ),

        // --- NEWS ---
        ApiCatalogEntry(
            id = "hacker_news",
            name = "Hacker News Firebase API",
            category = ApiCategory.NEWS,
            description = "Top tech, AI, and engineering stories from Y Combinator Hacker News.",
            docsUrl = "https://github.com/HackerNews/API",
            baseUrl = "https://hacker-news.firebaseio.com/v0",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Unknown",
            rateLimitPerMinute = 40,
            rateLimitNotes = "Generous read limits with Firebase CDN",
            pricingAndFreeTier = "100% Free public API",
            privacyNotes = "Read-only public stories feed",
            keywords = listOf("news", "tech news", "ai news", "headlines", "developments"),
            sampleQuery = "top",
        ),
        ApiCatalogEntry(
            id = "gnews_api",
            name = "GNews Headlines",
            category = ApiCategory.NEWS,
            description = "Global breaking news & keyword article search (requires user GNews API key).",
            docsUrl = "https://gnews.io/docs/v4",
            baseUrl = "https://gnews.io/api/v4/search",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = "apikey",
            corsInfo = "Yes",
            rateLimitPerMinute = 15,
            rateLimitNotes = "100 requests/day on free developer tier",
            pricingAndFreeTier = "Free tier with user GNews token",
            privacyNotes = "Key stored locally in DataStore Vault",
            keywords = listOf("gnews", "breaking news", "world news", "articles"),
            sampleQuery = "Android AI",
        ),
        ApiCatalogEntry(
            id = "newsapi",
            name = "NewsAPI Headlines",
            category = ApiCategory.NEWS,
            description = "Worldwide news sources & headlines (requires user NewsAPI key via header).",
            docsUrl = "https://newsapi.org/docs",
            baseUrl = "https://newsapi.org/v2/top-headlines",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = null,
            corsInfo = "Unknown",
            rateLimitPerMinute = 15,
            rateLimitNotes = "100 requests/day on Developer plan",
            pricingAndFreeTier = "Free developer plan for non-commercial use",
            privacyNotes = "Sent via X-Api-Key header; stored locally in Vault",
            keywords = listOf("newsapi", "top headlines", "journalism"),
            sampleQuery = "technology",
        ),

        // --- SEARCH ---
        ApiCatalogEntry(
            id = "wikipedia_summary",
            name = "Wikipedia REST Summary",
            category = ApiCategory.SEARCH,
            description = "Verified encyclopedic summaries & extracts via Wikimedia REST API.",
            docsUrl = "https://en.wikipedia.org/api/rest_v1/",
            baseUrl = "https://en.wikipedia.org/api/rest_v1/page/summary",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Send descriptive User-Agent header per Wikimedia policy",
            pricingAndFreeTier = "Free Creative Commons open API",
            privacyNotes = "Read-only encyclopedic lookup",
            keywords = listOf("search", "wiki", "who is", "what is", "science", "history"),
            sampleQuery = "Mars",
        ),
        ApiCatalogEntry(
            id = "openalex_works",
            name = "OpenAlex Scholarly Works",
            category = ApiCategory.SEARCH,
            description = "Open catalog of scientific papers, citations, authors & institutions.",
            docsUrl = "https://docs.openalex.org/",
            baseUrl = "https://api.openalex.org/works",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 25,
            rateLimitNotes = "Free shared budget / polite pool",
            pricingAndFreeTier = "Free CC0 open bibliographic catalog",
            privacyNotes = "Public academic query terms only",
            keywords = listOf("paper", "papers", "research paper", "journal", "citation", "openalex", "academic"),
            sampleQuery = "artificial intelligence",
        ),

        // --- MAPS ---
        ApiCatalogEntry(
            id = "nominatim_osm",
            name = "OpenStreetMap Nominatim",
            category = ApiCategory.MAPS,
            description = "Open geocoding & location coordinate lookup using OpenStreetMap data.",
            docsUrl = "https://nominatim.org/release-docs/latest/api/Search/",
            baseUrl = "https://nominatim.openstreetmap.org/search",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 15,
            rateLimitNotes = "Strict max 1 request/sec per Nominatim Usage Policy",
            pricingAndFreeTier = "Free OpenStreetMap foundation endpoint",
            privacyNotes = "Only location search string is transmitted",
            keywords = listOf("map", "maps", "location", "coordinates", "city", "geocode", "latitude"),
            sampleQuery = "Pune, India",
        ),

        // --- EDUCATION ---
        ApiCatalogEntry(
            id = "dictionary_api",
            name = "Free Dictionary API",
            category = ApiCategory.EDUCATION,
            description = "Definitions, phonetics, and usage examples for educational queries.",
            docsUrl = "https://dictionaryapi.dev/",
            baseUrl = "https://api.dictionaryapi.dev/api/v2/entries/en",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Public community-hosted dictionary endpoint",
            pricingAndFreeTier = "Free, no API key required",
            privacyNotes = "Single word lookup only",
            keywords = listOf("define", "meaning", "dictionary", "education", "study", "vocabulary"),
            sampleQuery = "resilience",
        ),
        ApiCatalogEntry(
            id = "open_trivia",
            name = "Open Trivia DB",
            category = ApiCategory.EDUCATION,
            description = "Trivia & study quiz questions across science, tech, and general knowledge.",
            docsUrl = "https://opentdb.com/api_config.php",
            baseUrl = "https://opentdb.com/api.php",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 12,
            rateLimitNotes = "1 call per 5 seconds per IP enforced by OpenTDB",
            pricingAndFreeTier = "100% Free CC BY-SA question bank",
            privacyNotes = "No personal data transmitted",
            keywords = listOf("trivia", "quiz", "flashcard", "test knowledge"),
            sampleQuery = "science",
        ),

        // --- MOVIES ---
        ApiCatalogEntry(
            id = "tvmaze_shows",
            name = "TVMaze Movies & Shows",
            category = ApiCategory.MOVIES,
            description = "Search television shows, series ratings, schedules, and summaries.",
            docsUrl = "https://www.tvmaze.com/api",
            baseUrl = "https://api.tvmaze.com/search/shows",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "20 calls per 10 seconds per IP",
            pricingAndFreeTier = "Free CC BY-SA open tier",
            privacyNotes = "Public entertainment metadata query",
            keywords = listOf("movie", "movies", "show", "series", "episode", "cinema"),
            sampleQuery = "Severance",
        ),
        ApiCatalogEntry(
            id = "tmdb_movies",
            name = "TMDb Movie Database",
            category = ApiCategory.MOVIES,
            description = "Search global cinema catalog, cast & box-office metadata (user API key required).",
            docsUrl = "https://www.themoviedb.org/documentation/api",
            baseUrl = "https://api.themoviedb.org/3/search/movie",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = "api_key",
            corsInfo = "Unknown",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Free personal API key from themoviedb.org",
            pricingAndFreeTier = "Free for non-commercial developer & personal use",
            privacyNotes = "Key stored locally in DataStore Vault",
            keywords = listOf("tmdb", "box office", "filmography"),
            sampleQuery = "Inception",
        ),

        // --- GAMES ---
        ApiCatalogEntry(
            id = "cheapshark_games",
            name = "CheapShark PC Game Deals",
            category = ApiCategory.GAMES,
            description = "Search PC games pricing, store deals, and Metacritic scores.",
            docsUrl = "https://apidocs.cheapshark.com/",
            baseUrl = "https://www.cheapshark.com/api/1.0/games",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 25,
            rateLimitNotes = "Reasonable public throttling",
            pricingAndFreeTier = "Free public API",
            privacyNotes = "Read-only game title & deal lookup",
            keywords = listOf("game", "games", "gaming", "steam", "deal"),
            sampleQuery = "elden",
        ),
        ApiCatalogEntry(
            id = "pokeapi",
            name = "PokéAPI",
            category = ApiCategory.GAMES,
            description = "Comprehensive Pokémon abilities, stats, types & species data with no auth.",
            docsUrl = "https://pokeapi.co/",
            baseUrl = "https://pokeapi.co/api/v2/pokemon",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Fair-use static CDN caching recommended",
            pricingAndFreeTier = "100% Free open REST API",
            privacyNotes = "Public lookup by Pokémon name",
            keywords = listOf("pokemon", "pokedex", "pikachu", "pokeapi"),
            sampleQuery = "pikachu",
        ),

        // --- ANIMALS ---
        ApiCatalogEntry(
            id = "cat_fact",
            name = "CatFact Ninja",
            category = ApiCategory.ANIMALS,
            description = "Verified animal & feline facts endpoint with zero authentication.",
            docsUrl = "https://catfact.ninja/",
            baseUrl = "https://catfact.ninja/fact",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Public rate limits apply",
            pricingAndFreeTier = "Free",
            privacyNotes = "No personal data transmitted",
            keywords = listOf("animal", "animals", "cat", "pets", "wildlife"),
            sampleQuery = "fact",
        ),
        ApiCatalogEntry(
            id = "dog_ceo",
            name = "Dog CEO Breeds API",
            category = ApiCategory.ANIMALS,
            description = "Stanford Dog Dataset breed images & dog catalog with zero authentication.",
            docsUrl = "https://dog.ceo/dog-api/",
            baseUrl = "https://dog.ceo/api/breeds/image/random",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Generous public CDN limit",
            pricingAndFreeTier = "100% Free open API",
            privacyNotes = "No user identifiers sent",
            keywords = listOf("dog", "dogs", "puppy", "breed"),
            sampleQuery = "random",
        ),

        // --- MUSIC ---
        ApiCatalogEntry(
            id = "itunes_music",
            name = "iTunes Music Search",
            category = ApiCategory.MUSIC,
            description = "Search artists, tracks, albums, and release dates without an API key.",
            docsUrl = "https://performance-partners.apple.com/search-api",
            baseUrl = "https://itunes.apple.com/search",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "~20 calls per minute",
            pricingAndFreeTier = "Free public catalog endpoint",
            privacyNotes = "Public track/artist query string only",
            keywords = listOf("music", "song", "album", "artist", "track", "playlist"),
            sampleQuery = "Arijit Singh",
        ),

        // --- PRODUCTIVITY ---
        ApiCatalogEntry(
            id = "nager_holidays",
            name = "Nager.Date Public Holidays",
            category = ApiCategory.PRODUCTIVITY,
            description = "Worldwide upcoming public holidays & calendar planning dates.",
            docsUrl = "https://date.nager.at/Api",
            baseUrl = "https://date.nager.at/api/v3/NextPublicHolidaysWorldwide",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Public API with standard caching",
            pricingAndFreeTier = "Free MIT open-source service",
            privacyNotes = "No user data sent",
            keywords = listOf("holiday", "holidays", "calendar", "productivity", "schedule"),
            sampleQuery = "worldwide",
        ),

        // --- DEVELOPER TOOLS ---
        ApiCatalogEntry(
            id = "github_rest",
            name = "GitHub REST API",
            category = ApiCategory.DEVELOPER_TOOLS,
            description = "Inspect repositories, stars, issues, and profiles (optional token boosts quota).",
            docsUrl = "https://docs.github.com/en/rest",
            baseUrl = "https://api.github.com/search/repositories",
            authType = ApiAuthType.BEARER_TOKEN,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 10,
            rateLimitNotes = "60 req/hour unauthenticated; 5,000 req/hour with Personal Access Token",
            pricingAndFreeTier = "Free core REST API",
            privacyNotes = "Optional token stored locally in DataStore Vault",
            keywords = listOf("github", "repo", "repository", "code", "developer", "open source"),
            sampleQuery = "Jetpack Compose",
        ),

        // --- FINANCE ---
        ApiCatalogEntry(
            id = "frankfurter_fx",
            name = "Frankfurter Exchange Rates",
            category = ApiCategory.FINANCE,
            description = "Live ECB currency exchange rates & conversions without an API key.",
            docsUrl = "https://www.frankfurter.app/docs/",
            baseUrl = "https://api.frankfurter.app/latest",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 30,
            rateLimitNotes = "Unlimited reasonable public caching (updated daily by ECB)",
            pricingAndFreeTier = "Free open-source finance API",
            privacyNotes = "Currency codes only",
            keywords = listOf("finance", "currency", "usd", "inr", "eur", "exchange rate", "forex"),
            sampleQuery = "USD",
        ),
        ApiCatalogEntry(
            id = "coingecko_crypto",
            name = "CoinGecko Crypto Prices",
            category = ApiCategory.FINANCE,
            description = "Live cryptocurrency market prices in USD & INR with zero authentication.",
            docsUrl = "https://docs.coingecko.com/reference/introduction",
            baseUrl = "https://api.coingecko.com/api/v3/simple/price",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 15,
            rateLimitNotes = "10–30 calls/min on public Demo tier",
            pricingAndFreeTier = "Free public price endpoint",
            privacyNotes = "Coin IDs only; no wallet or account identifiers",
            keywords = listOf("crypto", "bitcoin", "btc", "ethereum", "eth", "solana", "coingecko"),
            sampleQuery = "bitcoin",
        ),
        ApiCatalogEntry(
            id = "alpha_vantage",
            name = "Alpha Vantage Markets",
            category = ApiCategory.FINANCE,
            description = "Real-time stock equity quotes & market series (requires user Alpha Vantage key).",
            docsUrl = "https://www.alphavantage.co/documentation/",
            baseUrl = "https://www.alphavantage.co/query",
            authType = ApiAuthType.API_KEY,
            requiresAuth = true,
            apiKeyParamName = "apikey",
            corsInfo = "Unknown",
            rateLimitPerMinute = 5,
            rateLimitNotes = "25 requests/day on free API key",
            pricingAndFreeTier = "Free key at alphavantage.co",
            privacyNotes = "Key stored locally in DataStore Vault",
            keywords = listOf("stock", "stocks", "nasdaq", "equity", "ticker", "alpha vantage"),
            sampleQuery = "IBM",
        ),

        // --- ENTERTAINMENT ---
        ApiCatalogEntry(
            id = "advice_slip",
            name = "Advice Slip API",
            category = ApiCategory.ENTERTAINMENT,
            description = "Lightweight advice & entertainment quotes API with no auth.",
            docsUrl = "https://api.adviceslip.com/",
            baseUrl = "https://api.adviceslip.com/advice",
            authType = ApiAuthType.NONE,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "Caches random slip every 2 seconds server-side",
            pricingAndFreeTier = "Free",
            privacyNotes = "No personal identifiers sent",
            keywords = listOf("advice", "quote", "entertainment", "fun"),
            sampleQuery = "random",
        ),

        // --- ARTIFICIAL INTELLIGENCE ---
        ApiCatalogEntry(
            id = "huggingface_models",
            name = "Hugging Face Model Hub",
            category = ApiCategory.ARTIFICIAL_INTELLIGENCE,
            description = "Discover open-weight AI models, licenses, downloads & pipeline tags (optional token).",
            docsUrl = "https://huggingface.co/docs/hub/api",
            baseUrl = "https://huggingface.co/api/models",
            authType = ApiAuthType.BEARER_TOKEN,
            requiresAuth = false,
            corsInfo = "Yes",
            rateLimitPerMinute = 20,
            rateLimitNotes = "Public catalog readable without token; token raises quota",
            pricingAndFreeTier = "Free Hub metadata API",
            privacyNotes = "Public model search query only",
            keywords = listOf("ai", "model", "llm", "huggingface", "artificial intelligence", "ml"),
            sampleQuery = "gemma",
        ),
    )

    fun findById(apiId: String): ApiCatalogEntry? = catalog.firstOrNull { it.id == apiId }

    fun searchCatalog(query: String, category: ApiCategory? = null): List<ApiCatalogEntry> {
        val q = query.trim().lowercase()
        return catalog.filter { entry ->
            val catOk = category == null || entry.category == category
            val qOk = q.isEmpty() ||
                entry.name.lowercase().contains(q) ||
                entry.description.lowercase().contains(q) ||
                entry.category.displayName.lowercase().contains(q) ||
                entry.keywords.any { it.contains(q) }
            catOk && qOk
        }
    }

    fun buildRequestUrl(entry: ApiCatalogEntry, rawQuery: String): String {
        val clean = rawQuery.trim().ifBlank { entry.sampleQuery }.ifBlank { "Android" }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return when (entry.id) {
            "open_meteo" -> {
                val (lat, lon) = resolveQuickCoordinates(clean)
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto"
            }
            "openweathermap" -> "https://api.openweathermap.org/data/2.5/weather?q=$encoded&units=metric"
            "spaceflight_news" -> "https://api.spaceflightnewsapi.net/v4/articles/?search=$encoded&limit=3"
            "sunrise_sunset" -> {
                val (lat, lon) = resolveQuickCoordinates(clean)
                "https://api.sunrise-sunset.org/json?lat=$lat&lng=$lon&formatted=0"
            }
            "nasa_apod" -> "https://api.nasa.gov/planetary/apod"
            "open_library" -> "https://openlibrary.org/search.json?q=$encoded&limit=3"
            "hacker_news" -> "https://hacker-news.firebaseio.com/v0/topstories.json"
            "gnews_api" -> "https://gnews.io/api/v4/search?q=$encoded&lang=en&max=3"
            "newsapi" -> "https://newsapi.org/v2/top-headlines?q=$encoded&language=en&pageSize=3"
            "wikipedia_summary" -> {
                val wikiSlug = clean.replace(" ", "_")
                "https://en.wikipedia.org/api/rest_v1/page/summary/${URLEncoder.encode(wikiSlug, "UTF-8")}"
            }
            "openalex_works" -> "https://api.openalex.org/works?search=$encoded&per-page=3"
            "nominatim_osm" -> "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=3"
            "dictionary_api" -> {
                val word = clean.split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: "resilience"
                "https://api.dictionaryapi.dev/api/v2/entries/en/${URLEncoder.encode(word, "UTF-8")}"
            }
            "open_trivia" -> "https://opentdb.com/api.php?amount=3&type=multiple"
            "tvmaze_shows" -> "https://api.tvmaze.com/search/shows?q=$encoded"
            "tmdb_movies" -> "https://api.themoviedb.org/3/search/movie?query=$encoded"
            "cheapshark_games" -> "https://www.cheapshark.com/api/1.0/games?title=$encoded&limit=3"
            "pokeapi" -> {
                val mon = clean.lowercase().split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: "pikachu"
                "https://pokeapi.co/api/v2/pokemon/${URLEncoder.encode(mon, "UTF-8")}"
            }
            "cat_fact" -> "https://catfact.ninja/fact"
            "dog_ceo" -> "https://dog.ceo/api/breeds/image/random"
            "itunes_music" -> "https://itunes.apple.com/search?term=$encoded&limit=3"
            "nager_holidays" -> "https://date.nager.at/api/v3/NextPublicHolidaysWorldwide"
            "github_rest" -> "https://api.github.com/search/repositories?q=$encoded&per_page=3"
            "frankfurter_fx" -> {
                val base = clean.uppercase().take(3).takeIf { it.length == 3 && it.all(Char::isLetter) } ?: "USD"
                "https://api.frankfurter.app/latest?from=$base&to=INR,EUR,GBP"
            }
            "coingecko_crypto" -> {
                val coin = clean.lowercase().split(Regex("[,\\s]+")).firstOrNull { it.isNotBlank() } ?: "bitcoin"
                val ids = if (coin in setOf("bitcoin", "ethereum", "solana", "dogecoin")) "$coin,ethereum" else "bitcoin,ethereum"
                "https://api.coingecko.com/api/v3/simple/price?ids=$ids&vs_currencies=usd,inr"
            }
            "alpha_vantage" -> {
                val symbol = clean.uppercase().split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: "IBM"
                "https://www.alphavantage.co/query?function=GLOBAL_QUOTE&symbol=${URLEncoder.encode(symbol, "UTF-8")}"
            }
            "advice_slip" -> "https://api.adviceslip.com/advice"
            "huggingface_models" -> "https://huggingface.co/api/models?search=$encoded&limit=3"
            else -> entry.baseUrl
        }
    }

    private fun resolveQuickCoordinates(locationHint: String): Pair<Double, Double> {
        val lower = locationHint.lowercase()
        return when {
            "mumbai" in lower -> 19.0760 to 72.8777
            "pune" in lower -> 18.5204 to 73.8567
            "bangalore" in lower || "bengaluru" in lower -> 12.9716 to 77.5946
            "london" in lower -> 51.5072 to -0.1276
            "new york" in lower || "nyc" in lower -> 40.7128 to -74.0060
            "tokyo" in lower -> 35.6762 to 139.6503
            "hyderabad" in lower -> 17.3850 to 78.4867
            else -> 28.6139 to 77.2090 // New Delhi default
        }
    }
}
