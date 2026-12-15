package com.horizon.ytmusic.data

object ThemeCssGenerator {

    fun buildThemeCss(
        preset: ThemePreset,
        albumRgb: Triple<Int, Int, Int> = Triple(56, 189, 248),
    ): String {
        val (r, g, b) = albumRgb
        val baseVars = """
            :root {
              --ytmd-album-r: $r;
              --ytmd-album-g: $g;
              --ytmd-album-b: $b;
              --ytmd-blur: 20px;
              --ytmd-tint-alpha: 0.30;
            }
            /* Hide mobile "Open App" / "Get the app" prompts including left rail entry */
            ytmusic-open-app-button-renderer,
            .open-app-button,
            ytmusic-mealbar-promo-renderer,
            .ytmusic-mealbar-promo-renderer,
            a[href*="play.google.com/store/apps/details?id=com.google.android.apps.youtube.music"],
            a[href^="intent:"],
            button[aria-label*="Open app" i],
            a[aria-label*="Open app" i],
            button[aria-label*="Get the app" i],
            a[aria-label*="Get the app" i],
            [data-horizon-hidden="open-app"] {
              display: none !important;
            }

            /* Hide the persistent left mini-guide strip (Home/Explore/Library/Open app are still in the ☰ menu)
               and reclaim full-width edge-to-edge content on phones & tablets */
            #mini-guide-background,
            ytmusic-app-layout #mini-guide,
            #mini-guide,
            ytmusic-mini-guide-renderer {
              display: none !important;
              width: 0px !important;
            }
            ytmusic-app-layout {
              --ytmusic-mini-guide-width: 0px !important;
            }
            ytmusic-app-layout:not([guide-persistent-and-open]) {
              --ytmusic-guide-width: 0px !important;
            }
            ytmusic-app-layout:not([guide-persistent-and-open]) #content,
            ytmusic-app-layout:not([guide-persistent-and-open]) #browse-page {
              margin-left: 0px !important;
            }
        """.trimIndent()

        val themeCss = when (preset) {
            ThemePreset.HORIZON_AURORA -> """
                :root {
                  --ytmd-accent: #38BDF8;
                  --ytmd-accent-soft: rgba(56, 189, 248, 0.20);
                  --ytmd-bar-border: rgba(94, 234, 212, 0.16);
                }
                html, body, ytmusic-app, ytmusic-browse-response, #browse-page, ytm-app {
                  background:
                    radial-gradient(circle at 20% 15%, rgba(56, 189, 248, 0.18) 0%, transparent 48%),
                    radial-gradient(circle at 82% 85%, rgba(168, 85, 247, 0.15) 0%, transparent 48%),
                    linear-gradient(135deg, #1E1B4B 0%, #0F172A 52%, #042F2E 100%) !important;
                  background-attachment: fixed !important;
                }
                #nav-bar-background, ytmusic-nav-bar, ytmusic-pivot-bar-renderer,
                #guide-wrapper, ytmusic-guide-renderer, #mini-guide-background,
                .mobile-topbar-header, ytm-mobile-topbar-renderer {
                  background: rgba(9, 13, 28, 0.78) !important;
                  backdrop-filter: blur(var(--ytmd-blur)) saturate(145%) !important;
                  -webkit-backdrop-filter: blur(var(--ytmd-blur)) saturate(145%) !important;
                  border-color: rgba(94, 234, 212, 0.14) !important;
                }
                ytmusic-player-bar, .player-bar-background {
                  background: rgba(9, 13, 28, 0.88) !important;
                  backdrop-filter: blur(var(--ytmd-blur)) saturate(150%) !important;
                  -webkit-backdrop-filter: blur(var(--ytmd-blur)) saturate(150%) !important;
                  border-top: 1px solid rgba(56, 189, 248, 0.24) !important;
                }
                ytmusic-player-page {
                  background:
                    radial-gradient(circle at 35% 30%, rgba(45, 212, 191, 0.22) 0%, transparent 55%),
                    linear-gradient(135deg, #1E1B4B 0%, #0F172A 55%, #042F2E 100%) !important;
                }
                ytmusic-chip-cloud-chip-renderer a {
                  background: rgba(30, 41, 59, 0.75) !important;
                  border: 1px solid rgba(94, 234, 212, 0.18) !important;
                  border-radius: 999px !important;
                }
                ytmusic-two-row-item-renderer img, ytmusic-player-bar img.image {
                  border-radius: 12px !important;
                }
            """.trimIndent()

            ThemePreset.DYNAMIC_GLASS -> """
                :root {
                  --ytmd-accent: rgb(var(--ytmd-album-r), var(--ytmd-album-g), var(--ytmd-album-b));
                  --ytmd-accent-soft: rgba(var(--ytmd-album-r), var(--ytmd-album-g), var(--ytmd-album-b), 0.24);
                }
                html, body, ytmusic-app, ytmusic-browse-response, #browse-page, ytm-app {
                  background:
                    radial-gradient(
                      circle at 18% 12%,
                      rgba(var(--ytmd-album-r), var(--ytmd-album-g), var(--ytmd-album-b), var(--ytmd-tint-alpha)) 0%,
                      rgba(12, 12, 18, 0.96) 58%
                    ),
                    #0c0c12 !important;
                  background-attachment: fixed !important;
                  transition: background 0.8s ease !important;
                }
                #nav-bar-background, ytmusic-nav-bar, ytmusic-pivot-bar-renderer,
                #guide-wrapper, ytmusic-guide-renderer, #mini-guide-background {
                  background: rgba(14, 14, 22, 0.72) !important;
                  backdrop-filter: blur(var(--ytmd-blur)) saturate(140%) !important;
                  -webkit-backdrop-filter: blur(var(--ytmd-blur)) saturate(140%) !important;
                }
                ytmusic-player-bar, .player-bar-background {
                  background: rgba(16, 16, 24, 0.84) !important;
                  border-top: 1px solid rgba(var(--ytmd-album-r), var(--ytmd-album-g), var(--ytmd-album-b), 0.35) !important;
                }
                ytmusic-player-page {
                  background:
                    radial-gradient(
                      circle at 35% 30%,
                      rgba(var(--ytmd-album-r), var(--ytmd-album-g), var(--ytmd-album-b), var(--ytmd-tint-alpha)) 0%,
                      rgba(10, 10, 15, 0.96) 70%
                    ) !important;
                }
                ytmusic-two-row-item-renderer img, ytmusic-player-bar img.image {
                  border-radius: 10px !important;
                }
            """.trimIndent()

            ThemePreset.OLED_BLACK -> """
                :root {
                  --ytmd-accent: #ffffff;
                  --ytmd-accent-soft: rgba(255, 255, 255, 0.14);
                }
                html, body, ytmusic-app, ytmusic-browse-response, #browse-page,
                #nav-bar-background, ytmusic-nav-bar, ytmusic-pivot-bar-renderer,
                #guide-wrapper, ytmusic-guide-renderer, #mini-guide-background,
                ytmusic-player-page, ytmusic-player-bar, .player-bar-background, ytm-app {
                  background: #000000 !important;
                }
                ytmusic-player-bar {
                  border-top: 1px solid #1c1c1c !important;
                }
            """.trimIndent()

            ThemePreset.CATPPUCCIN_MOCHA -> """
                :root {
                  --ytmd-accent: #cba6f7;
                  --ytmd-accent-soft: rgba(203, 166, 247, 0.20);
                }
                html, body, ytmusic-app, ytmusic-browse-response, #browse-page, ytmusic-player-page, ytm-app {
                  background: #1e1e2e !important;
                  color: #cdd6f4 !important;
                }
                #nav-bar-background, ytmusic-nav-bar, ytmusic-pivot-bar-renderer,
                #guide-wrapper, ytmusic-guide-renderer, #mini-guide-background {
                  background: #181825 !important;
                  border-color: #313244 !important;
                }
                ytmusic-player-bar, .player-bar-background {
                  background: #11111b !important;
                  border-top: 1px solid #313244 !important;
                }
                ytmusic-chip-cloud-chip-renderer a {
                  background: #313244 !important;
                  color: #cdd6f4 !important;
                  border-radius: 999px !important;
                }
                ytmusic-two-row-item-renderer img, ytmusic-player-bar img.image {
                  border-radius: 12px !important;
                }
            """.trimIndent()

            ThemePreset.EMERALD_DARK -> """
                :root {
                  --ytmd-accent: #1db954;
                  --ytmd-accent-soft: rgba(29, 185, 84, 0.20);
                }
                html, body, ytmusic-app, ytmusic-browse-response, #browse-page, ytmusic-player-page, ytm-app {
                  background: linear-gradient(180deg, #1f1f1f 0%, #121212 240px, #121212 100%) !important;
                }
                #nav-bar-background, ytmusic-nav-bar, ytmusic-pivot-bar-renderer,
                #guide-wrapper, ytmusic-guide-renderer, #mini-guide-background {
                  background: #000000 !important;
                }
                ytmusic-player-bar, .player-bar-background {
                  background: #181818 !important;
                  border-top: 1px solid #282828 !important;
                }
            """.trimIndent()

            ThemePreset.DEFAULT -> """
                :root {
                  --ytmd-accent: #ff0033;
                  --ytmd-accent-soft: rgba(255, 0, 51, 0.20);
                }
            """.trimIndent()
        }

        return "$baseVars\n$themeCss"
    }

    data class ProgressBarStyleSpec(
        val bg: String,
        val knob: String,
        val stops: List<String>,
    )

    fun resolveProgressBarColors(
        progressPreset: ProgressBarPreset,
        customHex: String,
        themePreset: ThemePreset,
        albumRgb: Triple<Int, Int, Int> = Triple(56, 189, 248),
    ): ProgressBarStyleSpec {
        return when (progressPreset) {
            ProgressBarPreset.AURORA -> ProgressBarStyleSpec(
                bg = "linear-gradient(90deg, #2DD4BF 0%, #38BDF8 50%, #A855F7 100%)",
                knob = "#5EEAD4",
                stops = listOf("#2DD4BF", "#38BDF8", "#A855F7"),
            )
            ProgressBarPreset.EMERALD -> ProgressBarStyleSpec(
                bg = "linear-gradient(90deg, #10B981, #34D399)",
                knob = "#34D399",
                stops = listOf("#10B981", "#34D399"),
            )
            ProgressBarPreset.VIOLET -> ProgressBarStyleSpec(
                bg = "linear-gradient(90deg, #8B5CF6, #D946EF)",
                knob = "#C084FC",
                stops = listOf("#8B5CF6", "#D946EF"),
            )
            ProgressBarPreset.ROSE -> ProgressBarStyleSpec(
                bg = "linear-gradient(90deg, #F43F5E, #FB7185)",
                knob = "#FB7185",
                stops = listOf("#F43F5E", "#FB7185"),
            )
            ProgressBarPreset.AMBER -> ProgressBarStyleSpec(
                bg = "linear-gradient(90deg, #F59E0B, #FBBF24)",
                knob = "#FBBF24",
                stops = listOf("#F59E0B", "#FBBF24"),
            )
            ProgressBarPreset.CUSTOM -> {
                val safe = sanitizeHex(customHex)
                ProgressBarStyleSpec(bg = safe, knob = safe, stops = listOf(safe, safe))
            }
            ProgressBarPreset.ACCENT -> {
                val accent = if (themePreset == ThemePreset.DYNAMIC_GLASS) {
                    "rgb(${albumRgb.first}, ${albumRgb.second}, ${albumRgb.third})"
                } else {
                    themePreset.accentHex
                }
                ProgressBarStyleSpec(bg = accent, knob = accent, stops = listOf(accent, accent))
            }
        }
    }

    fun buildProgressBarCss(
        progressPreset: ProgressBarPreset,
        customHex: String,
        themePreset: ThemePreset,
        albumRgb: Triple<Int, Int, Int> = Triple(56, 189, 248),
    ): String {
        val spec = resolveProgressBarColors(progressPreset, customHex, themePreset, albumRgb)
        val bg = spec.bg
        val knob = spec.knob

        val isGrad = bg.contains("gradient")
        return """
            html, body, ytmusic-app, ytmusic-player-bar, #progress-bar,
            tp-yt-paper-slider, tp-yt-paper-progress,
            .ytMusicMiniPlayerProgressBarWrapper, .ytMusicMiniPlayerProgressBar {
              --paper-slider-active-color: $knob !important;
              --paper-slider-knob-color: $knob !important;
              --paper-slider-knob-start-color: $knob !important;
              --paper-progress-active-color: $knob !important;
              --ytmusic-player-bar-progress-color: $bg !important;
              --yt-spec-static-brand-red: $knob !important;
              accent-color: $knob !important;
            }
            #primaryProgress,
            #primaryProgress.tp-yt-paper-progress,
            .ytp-play-progress,
            .progress-bar-played,
            [data-ytmd-prog="1"] {
              background: $bg !important;
              background-color: $knob !important;
              background-image: ${if (isGrad) bg else "none"} !important;
            }
            #sliderKnobInner,
            #sliderKnobInner.tp-yt-paper-slider,
            .slider-knob-inner,
            .ytp-scrubber-button,
            input.ytMusicMiniPlayerProgressBar::-webkit-slider-thumb,
            [data-ytmd-knob="1"] {
              background: $knob !important;
              background-color: $knob !important;
              border-color: $knob !important;
              box-shadow: 0 0 10px $knob !important;
            }
        """.trimIndent()
    }

    fun buildMobileAppLayoutCss(enabled: Boolean): String {
        if (!enabled) {
            // In default view, hide mood filter chips (Podcasts, Relax, Sleep, etc.) so they are exclusive to Mobile App Layout
            return """
                ytmusic-chip-cloud-renderer,
                #header ytmusic-chip-cloud-renderer {
                  display: none !important;
                }
            """.trimIndent()
        }
        return """
            /* Native Mobile App Layout: Clean Header (Music left, ✦ + Avatar flush right) */
            ytmusic-nav-bar #guide-button,
            ytmusic-nav-bar yt-icon-button.guide-icon {
              display: none !important;
            }
            ytmusic-nav-bar {
              display: flex !important;
              align-items: center !important;
              justify-content: space-between !important;
              padding: 0 12px !important;
              height: 54px !important;
            }
            ytmusic-nav-bar .center-content {
              flex: 1 1 auto !important;
            }
            ytmusic-nav-bar .right-content {
              margin-left: auto !important;
              display: flex !important;
              align-items: center !important;
              justify-content: flex-end !important;
            }
            /* Hide the idle top search trigger when closed (Search lives on the Bottom Nav Bar),
               but let it expand full-width when opened! */
            ytmusic-nav-bar ytmusic-search-box:not([opened]) {
              opacity: 0 !important;
              pointer-events: none !important;
              width: 0 !important;
              overflow: hidden !important;
            }
            ytmusic-nav-bar ytmusic-search-box[opened] {
              opacity: 1 !important;
              pointer-events: auto !important;
              width: 100% !important;
            }
            /* Fixed/sticky compact mood filter chips (Podcasts, Relax, Sleep, Sad...) */
            ytmusic-chip-cloud-renderer {
              position: sticky !important;
              top: 0px !important;
              z-index: 30 !important;
              padding: 6px 12px 8px !important;
              margin: 0 !important;
              background: rgba(9, 13, 28, 0.86) !important;
              backdrop-filter: blur(16px) !important;
              -webkit-backdrop-filter: blur(16px) !important;
            }
            ytmusic-chip-cloud-chip-renderer {
              margin-right: 8px !important;
            }
            ytmusic-chip-cloud-chip-renderer a {
              border-radius: 8px !important;
              height: 32px !important;
              line-height: 32px !important;
              padding: 0 12px !important;
              min-width: 0 !important;
              font-size: 13px !important;
              font-weight: 500 !important;
            }
            /* Speed Dial 3x3 square tile grid for the first Home shelf */
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type {
              margin-top: 4px !important;
              margin-bottom: 12px !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-carousel-shelf-basic-header-renderer {
              display: none !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-carousel,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type #items-container {
              overflow: visible !important;
              height: auto !important;
              max-height: none !important;
              width: 100% !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type #items.ytmusic-carousel,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type #items {
              display: grid !important;
              grid-template-columns: repeat(3, minmax(0, 1fr)) !important;
              grid-auto-flow: row !important;
              grid-template-rows: auto !important;
              white-space: normal !important;
              width: 100% !important;
              box-sizing: border-box !important;
              gap: 8px !important;
              transform: none !important;
              padding: 4px 12px 8px !important;
              overflow: visible !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer {
              width: 100% !important;
              min-width: 0 !important;
              max-width: 100% !important;
              position: relative !important;
              border-radius: 12px !important;
              overflow: hidden !important;
              aspect-ratio: 1 / 1 !important;
              margin: 0 !important;
              padding: 0 !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer:nth-child(n+10) {
              display: none !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer .image-wrapper,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer ytmusic-thumbnail-renderer,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer img {
              width: 100% !important;
              height: 100% !important;
              object-fit: cover !important;
              border-radius: 12px !important;
            }
            /* Hide oversized white play button overlay on the 3x3 Speed Dial tiles */
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer ytmusic-play-button-renderer,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer ytmusic-item-thumbnail-overlay-renderer {
              display: none !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer .details {
              position: absolute !important;
              left: 0 !important;
              right: 0 !important;
              bottom: 0 !important;
              margin: 0 !important;
              padding: 20px 6px 5px !important;
              background: linear-gradient(180deg, transparent 0%, rgba(0, 0, 0, 0.86) 100%) !important;
              pointer-events: none !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer .title {
              font-size: 11px !important;
              line-height: 1.2 !important;
              font-weight: 600 !important;
              color: #ffffff !important;
              white-space: nowrap !important;
              overflow: hidden !important;
              text-overflow: ellipsis !important;
              display: block !important;
            }
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer .subtitle,
            body.horizon-home-page ytmusic-carousel-shelf-renderer:first-of-type ytmusic-two-row-item-renderer ytmusic-menu-renderer {
              display: none !important;
            }
            /* Hide carousel prev/next arrow buttons in mobile layout */
            ytmusic-carousel-shelf-renderer #previous-items-button,
            ytmusic-carousel-shelf-renderer #next-items-button {
              display: none !important;
            }
        """.trimIndent()
    }

    fun sanitizeHex(hex: String): String {
        val cleaned = hex.trim().removePrefix("#")
        return if (cleaned.matches(Regex("^[0-9a-fA-F]{6}$"))) "#$cleaned" else "#38BDF8"
    }
}
