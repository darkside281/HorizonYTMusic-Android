package com.horizon.ytmusic.webview

import android.webkit.WebView
import org.json.JSONObject

object HorizonInjector {

    // Mobile Chrome UA without "; wv" so Google Sign-In works cleanly on accounts.google.com
    const val MOBILE_CHROME_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun injectBridgeScript(
        webView: WebView,
        autoDismissStillListening: Boolean,
        mobileAppLayout: Boolean = false,
    ) {
        val js = """
            (function() {
              window.__horizonMobileLayout = ${if (mobileAppLayout) "true" else "false"};
              if (window.__horizonBridgeInstalled) {
                window.__horizonAutoDismiss = ${if (autoDismissStillListening) "true" else "false"};
                if (window.__horizonRefreshStudioBtn) window.__horizonRefreshStudioBtn();
                return;
              }
              window.__horizonBridgeInstalled = true;
              window.__horizonAutoDismiss = ${if (autoDismissStillListening) "true" else "false"};

              // Prevent page visibility throttling from pausing audio in background
              try {
                Object.defineProperty(document, 'hidden', { get: () => false, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: () => 'visible', configurable: true });
              } catch (e) {}

              function getVideo() {
                const candidates = Array.from(document.querySelectorAll('video, audio'));
                if (!candidates.length) return null;
                // Prefer actively playing media element with valid duration
                const playing = candidates.find(v => !v.paused && !v.ended && v.readyState > 1 && Number.isFinite(v.duration) && v.duration > 0);
                if (playing) return playing;
                const main = document.querySelector('video.html5-main-video');
                if (main && Number.isFinite(main.duration) && main.duration > 0) return main;
                const withDur = candidates.find(v => Number.isFinite(v.duration) && v.duration > 0);
                return withDur || main || candidates[0];
              }

              function parseTimeText(str) {
                const parts = String(str || '').trim().split(':').map(n => parseInt(n, 10));
                if (parts.some(isNaN)) return 0;
                if (parts.length === 2) return parts[0] * 60 + parts[1];
                if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
                return 0;
              }

              // Capture MediaSession metadata assignments directly in case WebView doesn't reflect them
              window.__horizonLastMeta = { title: '', artist: '', album: '', artworkUrl: '' };
              try {
                if (typeof MediaSession !== 'undefined' && MediaSession.prototype) {
                  const desc = Object.getOwnPropertyDescriptor(MediaSession.prototype, 'metadata');
                  if (desc && desc.set) {
                    Object.defineProperty(MediaSession.prototype, 'metadata', {
                      configurable: true,
                      get: function() { return desc.get ? desc.get.call(this) : null; },
                      set: function(val) {
                        if (val) {
                          let art = '';
                          if (val.artwork && val.artwork.length > 0) {
                            art = (val.artwork[val.artwork.length - 1] && val.artwork[val.artwork.length - 1].src) || '';
                          }
                          window.__horizonLastMeta = {
                            title: val.title || '',
                            artist: val.artist || '',
                            album: val.album || '',
                            artworkUrl: art,
                          };
                        }
                        return desc.set.call(this, val);
                      }
                    });
                  }
                }
              } catch (e) {}

              function readMetadata() {
                let title = '';
                let artist = '';
                let album = '';
                let artworkUrl = '';

                // 1. Live MediaSession metadata (direct or intercepted)
                try {
                  const ms = (navigator.mediaSession && navigator.mediaSession.metadata) || window.__horizonLastMeta;
                  if (ms) {
                    title = ms.title || '';
                    artist = ms.artist || '';
                    album = ms.album || '';
                    if (ms.artwork && ms.artwork.length > 0) {
                      const best = ms.artwork[ms.artwork.length - 1];
                      artworkUrl = (best && best.src) || '';
                    } else if (ms.artworkUrl) {
                      artworkUrl = ms.artworkUrl;
                    }
                  }
                } catch (e) {}

                // 2. YouTube internal player API (#movie_player.getVideoData())
                try {
                  const mp = document.getElementById('movie_player') || document.querySelector('#movie_player');
                  if (mp && typeof mp.getVideoData === 'function') {
                    const vd = mp.getVideoData();
                    if (vd) {
                      if (!title && vd.title) title = String(vd.title).trim();
                      if (!artist && vd.author) artist = String(vd.author).trim();
                    }
                  }
                } catch (e) {}

                // 3. Classic + Mobile Wiz MiniPlayer + Queue selected item DOM selectors
                if (!title) {
                  const tEl = document.querySelector(
                    'ytmusic-player-bar .title.ytmusic-player-bar, ' +
                    'ytmusic-player-bar yt-formatted-string.title, ' +
                    'ytmusic-player-bar .title, ' +
                    '.ytMusicMiniPlayerTitle, ' +
                    '[class*="MiniPlayer"] [class*="Title"], ' +
                    '[class*="mini-player"] [class*="title"], ' +
                    'ytmusic-player-queue-item[selected] .song-title, ' +
                    'ytmusic-player-queue-item[play-button-state="playing"] .song-title, ' +
                    '.player-bar-title'
                  );
                  if (tEl) title = (tEl.textContent || '').trim();
                }
                if (!artist) {
                  const aEl = document.querySelector(
                    'ytmusic-player-bar .byline.ytmusic-player-bar, ' +
                    'ytmusic-player-bar yt-formatted-string.byline, ' +
                    'ytmusic-player-bar .byline, ' +
                    'ytmusic-player-bar .subtitle, ' +
                    '.ytMusicMiniPlayerSubtitle, ' +
                    '[class*="MiniPlayer"] [class*="Subtitle"], ' +
                    '[class*="mini-player"] [class*="subtitle"], ' +
                    'ytmusic-player-queue-item[selected] .byline, ' +
                    'ytmusic-player-queue-item[play-button-state="playing"] .byline, ' +
                    '.player-bar-subtitle'
                  );
                  if (aEl) artist = (aEl.textContent || '').trim();
                }

                // 4. Artwork + fallback text scan inside the player bar / mini-player container
                const artEl = document.querySelector(
                  'ytmusic-player-bar img.image, ' +
                  'ytmusic-player-bar img[src*="googleusercontent"], ' +
                  'ytmusic-player-bar img[src*="ytimg"], ' +
                  '#song-image img, ' +
                  'img.ytmusic-player-bar'
                );
                if (!artworkUrl && artEl && artEl.src && !artEl.src.startsWith('data:')) {
                  artworkUrl = artEl.src;
                }

                if ((!title || !artist) && artEl) {
                  try {
                    const bar = artEl.closest('ytmusic-player-bar, [class*="MiniPlayer"], [class*="player-bar"], header') || artEl.parentElement?.parentElement;
                    if (bar) {
                      const texts = [];
                      const walker = document.createTreeWalker(bar, NodeFilter.SHOW_TEXT);
                      let node;
                      while ((node = walker.nextNode())) {
                        const s = (node.nodeValue || '').trim();
                        if (s && s.length >= 1 && !/^\d+:\d+/.test(s) && !texts.includes(s)) {
                          texts.push(s);
                        }
                      }
                      if (!title && texts.length >= 1) title = texts[0];
                      if (!artist && texts.length >= 2) artist = texts[1];
                    }
                  } catch (e) {}
                }

                // 5. Final fallback: document.title ("Song Name - YouTube Music")
                if (!title && document.title) {
                  const cleaned = document.title.replace(/\s*[-–—]\s*YouTube Music\s*$/i, '').trim();
                  if (cleaned && !/^YouTube Music$/i.test(cleaned)) {
                    title = cleaned;
                  }
                }

                const video = getVideo();
                const isPlaying = !!(video && !video.paused && !video.ended && video.readyState > 1);
                let positionSec = video && Number.isFinite(video.currentTime) ? video.currentTime : 0;
                let durationSec = video && Number.isFinite(video.duration) ? video.duration : 0;

                if (positionSec <= 0 || durationSec <= 0) {
                  try {
                    const mp = document.getElementById('movie_player') || document.querySelector('#movie_player');
                    if (mp) {
                      if (positionSec <= 0 && typeof mp.getCurrentTime === 'function') positionSec = Number(mp.getCurrentTime()) || 0;
                      if (durationSec <= 0 && typeof mp.getDuration === 'function') durationSec = Number(mp.getDuration()) || 0;
                    }
                  } catch (e) {}
                }

                if (positionSec <= 0 || durationSec <= 0) {
                  const timeEl = document.querySelector('ytmusic-player-bar .time-info, .time-info');
                  if (timeEl && timeEl.textContent && timeEl.textContent.includes('/')) {
                    const [curStr, durStr] = timeEl.textContent.split('/');
                    if (positionSec <= 0) positionSec = parseTimeText(curStr);
                    if (durationSec <= 0) durationSec = parseTimeText(durStr);
                  }
                }

                return { title, artist, album, artworkUrl, isPlaying, positionSec, durationSec };
              }

              function emitState() {
                try {
                  if (window.HorizonBridge) {
                    window.HorizonBridge.onStateChanged(JSON.stringify(readMetadata()));
                  }
                } catch (e) {}
              }

              function emitTick() {
                try {
                  const meta = readMetadata();
                  if (window.HorizonBridge) {
                    window.HorizonBridge.onStateChanged(JSON.stringify(meta));
                    if (meta.isPlaying && meta.title) {
                      window.HorizonBridge.onTick(JSON.stringify(meta));
                    }
                  }
                } catch (e) {}
              }

              function checkStillListening() {
                if (!window.__horizonAutoDismiss) return;
                try {
                  const youThere = document.querySelector('ytmusic-you-there-renderer');
                  if (youThere) {
                    const btn = youThere.querySelector('yt-button-renderer button, button');
                    if (btn) btn.click();
                  }
                  const dialog = document.querySelector('tp-yt-paper-dialog:not([aria-hidden="true"])');
                  if (dialog && /still listening|continue watching|video paused/i.test(dialog.textContent || '')) {
                    const yesBtn = dialog.querySelector('#confirm-button button, yt-button-renderer#confirm-button, button');
                    if (yesBtn) yesBtn.click();
                  }
                } catch (e) {}
              }

              // Control hook called from Android MediaSession & Horizon Studio
              window.__horizonControl = function(action, value) {
                const video = getVideo();
                if (action === 'play') {
                  if (video && video.paused) {
                    video.play().catch(() => {});
                  } else {
                    const btn = document.querySelector('#play-pause-button, .play-pause-button');
                    if (btn) btn.click();
                  }
                } else if (action === 'pause') {
                  if (video && !video.paused) {
                    video.pause();
                  } else {
                    const btn = document.querySelector('#play-pause-button, .play-pause-button');
                    if (btn) btn.click();
                  }
                } else if (action === 'toggle') {
                  if (video) {
                    if (video.paused) video.play().catch(() => {});
                    else video.pause();
                  } else {
                    const btn = document.querySelector('#play-pause-button, .play-pause-button');
                    if (btn) btn.click();
                  }
                } else if (action === 'next') {
                  const btn = document.querySelector('.next-button, ytmusic-player-bar .next-button, [aria-label*="Next" i]');
                  if (btn) btn.click();
                } else if (action === 'previous') {
                  if (video && video.currentTime > 4) {
                    video.currentTime = 0;
                  } else {
                    const btn = document.querySelector('.previous-button, ytmusic-player-bar .previous-button, [aria-label*="Previous" i]');
                    if (btn) btn.click();
                  }
                } else if (action === 'seek' && typeof value === 'number') {
                  if (video && Number.isFinite(value)) {
                    video.currentTime = Math.max(0, value);
                  }
                }
                setTimeout(emitState, 180);
              };

              // Zero-flicker progress bar styling: inject pure CSS into Shadow DOM roots once
              // (never mutate inline styles on #primaryProgress during 1-second transform ticks)
              window.__horizonProgSpec = null;

              function styleWizInput(inp, force) {
                const spec = window.__horizonProgSpec;
                if (!spec || !inp) return;
                const { knob, stops } = spec;
                try {
                  const val = parseFloat(inp.value || '0') || 0;
                  const max = parseFloat(inp.max || '100') || 100;
                  const pct = max > 0 ? Math.max(0, Math.min(100, (val / max) * 100)) : 0;
                  const pctStr = pct.toFixed(1);
                  const styleKey = stops.join(',') + '|' + knob + '|' + pctStr;
                  if (!force && inp.dataset.horizonProgKey === styleKey) return;
                  let trackGrad;
                  if (stops.length >= 3) {
                    trackGrad = 'linear-gradient(90deg, ' + stops[0] + ' 0%, ' + stops[1] + ' ' + (pct * 0.5).toFixed(1) + '%, ' + stops[2] + ' ' + pctStr + '%, rgba(255,255,255,0.22) ' + pctStr + '%, rgba(255,255,255,0.22) 100%)';
                  } else {
                    trackGrad = 'linear-gradient(90deg, ' + stops[0] + ' 0%, ' + stops[1] + ' ' + pctStr + '%, rgba(255,255,255,0.22) ' + pctStr + '%, rgba(255,255,255,0.22) 100%)';
                  }
                  if (inp._horizonObs) inp._horizonObs.disconnect();
                  inp.dataset.horizonProgKey = styleKey;
                  inp.style.setProperty('background', trackGrad, 'important');
                  inp.style.setProperty('background-image', trackGrad, 'important');
                  inp.style.setProperty('accent-color', knob, 'important');
                  if (inp._horizonObs) {
                    inp._horizonObs.observe(inp, { attributes: true, attributeFilter: ['style', 'aria-valuenow'] });
                  }
                } catch (e) {}
              }

              function injectShadowProgressCss(root, cssText) {
                if (!root) return;
                try {
                  let tag = root.getElementById ? root.getElementById('horizon-shadow-prog') : root.querySelector('#horizon-shadow-prog');
                  if (!tag) {
                    tag = document.createElement('style');
                    tag.id = 'horizon-shadow-prog';
                    root.appendChild(tag);
                  }
                  if (tag.textContent !== cssText) {
                    tag.textContent = cssText;
                  }
                } catch (e) {}
              }

              window.__horizonApplyProgress = function(force) {
                const spec = window.__horizonProgSpec;
                if (!spec) return;
                const { bg, knob } = spec;
                const isGrad = bg.indexOf('gradient') !== -1;

                const shadowCss =
                  ':host { ' +
                  '  --paper-slider-active-color: ' + knob + ' !important; ' +
                  '  --paper-slider-knob-color: ' + knob + ' !important; ' +
                  '  --paper-slider-knob-start-color: ' + knob + ' !important; ' +
                  '  --paper-progress-active-color: ' + knob + ' !important; ' +
                  '  --yt-spec-static-brand-red: ' + knob + ' !important; ' +
                  '} ' +
                  '#primaryProgress, .ytp-play-progress, .progress-bar-played { ' +
                  '  background: ' + bg + ' !important; ' +
                  '  background-color: ' + knob + ' !important; ' +
                  '  background-image: ' + (isGrad ? bg : 'none') + ' !important; ' +
                  '} ' +
                  '#sliderKnobInner, .slider-knob-inner, .ytp-scrubber-button { ' +
                  '  background: ' + knob + ' !important; ' +
                  '  background-color: ' + knob + ' !important; ' +
                  '  border-color: ' + knob + ' !important; ' +
                  '}';

                // 1. Wiz MiniPlayer range input (<input class="ytMusicMiniPlayerProgressBar">)
                document.querySelectorAll('input.ytMusicMiniPlayerProgressBar').forEach(function(inp) {
                  if (!inp._horizonObs) {
                    inp._horizonObs = new MutationObserver(function() {
                      styleWizInput(inp, true);
                    });
                    inp._horizonObs.observe(inp, { attributes: true, attributeFilter: ['style', 'aria-valuenow'] });
                    inp.addEventListener('input', function() { styleWizInput(inp, true); }, { passive: true });
                  }
                  styleWizInput(inp, !!force);
                });

                // 2. Pierce open Shadow DOM trees on slider/progress components with pure CSS (no inline style churn)
                function walkShadowHosts(root) {
                  if (!root || !root.querySelectorAll) return;
                  root.querySelectorAll('ytmusic-player-bar, #progress-bar, tp-yt-paper-slider, tp-yt-paper-progress').forEach(function(host) {
                    if (host.shadowRoot) {
                      injectShadowProgressCss(host.shadowRoot, shadowCss);
                      walkShadowHosts(host.shadowRoot);
                    }
                  });
                }
                walkShadowHosts(document);
              };

              window.__horizonAppForeground = true;
              window.__horizonStudioOpen = false;

              // 250ms smooth position sync ONLY while Horizon Studio (Lyrics) is open and playing
              setInterval(function() {
                if (!window.__horizonStudioOpen) return;
                const video = getVideo();
                if (video && !video.paused && !video.ended) {
                  emitState();
                }
              }, 250);

              function hideOpenAppButtons() {
                try {
                  document.querySelectorAll('button, a, yt-button-renderer, tp-yt-paper-button, ytmusic-guide-entry-renderer').forEach(function(node) {
                    if (node.dataset && node.dataset.horizonHidden === 'open-app') return;
                    const txt = (node.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (txt === 'open app' || txt === 'open in app' || txt === 'get app' || txt === 'get the app') {
                      const target = node.closest('ytmusic-guide-entry-renderer, yt-button-renderer, ytmusic-open-app-button-renderer') || node;
                      if (target && target.dataset) target.dataset.horizonHidden = 'open-app';
                      target.style.setProperty('display', 'none', 'important');
                    }
                  });
                } catch (e) {}
              }

              function styleNavStudioButton(btn) {
                if (!btn) return;
                btn.style.cssText =
                  'position:static !important;display:inline-flex;align-items:center;gap:6px;' +
                  'height:32px;padding:0 11px;margin-right:10px;border-radius:999px;flex-shrink:0;' +
                  'cursor:pointer;opacity:0.95;box-shadow:none;' +
                  'background:rgba(255,255,255,0.08);border:1px solid rgba(94,234,212,0.35);' +
                  'color:#F1F5F9;font-size:12px;font-weight:600;' +
                  'font-family:Roboto,system-ui,-apple-system,sans-serif;' +
                  '-webkit-tap-highlight-color:transparent;';
                const dot = btn.querySelector('[data-role="dot"]');
                const sparkle = btn.querySelector('[data-role="sparkle"]');
                const label = btn.querySelector('[data-role="label"]');
                if (dot) dot.style.display = 'inline-block';
                if (sparkle) sparkle.style.display = 'none';
                if (label) label.style.display = 'inline';
              }

              window.__horizonRefreshStudioBtn = function() {
                styleNavStudioButton(document.getElementById('horizon-nav-studio-btn'));
              };

              function mountNavStudioButton() {
                try {
                  const target =
                    document.querySelector('ytmusic-nav-bar .right-content') ||
                    document.querySelector('ytmusic-nav-bar #right-content');
                  if (!target) return;

                  let btn = document.getElementById('horizon-nav-studio-btn');
                  if (!btn) {
                    // Use pure DOM APIs (no innerHTML) to satisfy YouTube Music's Trusted Types CSP
                    btn = document.createElement('button');
                    btn.id = 'horizon-nav-studio-btn';
                    btn.type = 'button';
                    btn.setAttribute('aria-label', 'Open Horizon Studio');

                    const dot = document.createElement('span');
                    dot.dataset.role = 'dot';
                    dot.style.cssText =
                      'width:8px;height:8px;border-radius:50%;flex-shrink:0;' +
                      'background:linear-gradient(135deg,#2DD4BF,#38BDF8,#A855F7);' +
                      'box-shadow:0 0 8px #38BDF8;';

                    const sparkle = document.createElement('span');
                    sparkle.dataset.role = 'sparkle';
                    sparkle.textContent = '\u2726';
                    sparkle.style.cssText = 'font-size:21px;line-height:1;color:#FFFFFF;';

                    const label = document.createElement('span');
                    label.dataset.role = 'label';
                    label.textContent = 'Studio';

                    btn.appendChild(dot);
                    btn.appendChild(sparkle);
                    btn.appendChild(label);

                    btn.addEventListener('click', function(e) {
                      e.preventDefault();
                      e.stopPropagation();
                      if (window.HorizonBridge && window.HorizonBridge.openStudio) {
                        window.HorizonBridge.openStudio();
                      }
                    });
                  }

                  styleNavStudioButton(btn);
                  if (btn.parentElement !== target) {
                    target.insertBefore(btn, target.firstChild);
                  }
                } catch (e) {}
              }

              function updatePageBodyClass() {
                try {
                  const isHome = location.pathname === '/' || location.pathname === '';
                  if (document.body) {
                    document.body.classList.toggle('horizon-home-page', isHome);
                  }
                } catch (e) {}
              }

              // Lightweight 1-second heartbeat ONLY while audio is playing (Private Wrapped ticks)
              setInterval(function() {
                const video = getVideo();
                if (video && !video.paused && !video.ended) {
                  emitTick();
                  checkStillListening();
                }
              }, 1000);

              // Calm 4-second UI maintenance ONLY while app is in foreground (zero background DOM scanning)
              setInterval(function() {
                if (!window.__horizonAppForeground) return;
                hideOpenAppButtons();
                mountNavStudioButton();
                updatePageBodyClass();
                if (window.__horizonApplyProgress) window.__horizonApplyProgress(false);
              }, 4000);

              hideOpenAppButtons();
              mountNavStudioButton();
              updatePageBodyClass();

              // Also hook media events for instant play/pause feedback
              document.addEventListener('play', emitState, true);
              document.addEventListener('pause', emitState, true);
              document.addEventListener('ended', emitState, true);
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun injectCss(webView: WebView, styleId: String, css: String) {
        val quotedId = JSONObject.quote(styleId)
        val quotedCss = JSONObject.quote(css)
        val js = """
            (function() {
              var id = $quotedId;
              var css = $quotedCss;
              var el = document.getElementById(id);
              if (!el) {
                el = document.createElement('style');
                el.id = id;
                (document.head || document.documentElement).appendChild(el);
              }
              if (el.textContent !== css) {
                el.textContent = css;
              }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun applyProgressBarJs(webView: WebView, bg: String, knob: String, stops: List<String>) {
        val stopsArray = stops.joinToString(prefix = "[", postfix = "]") { JSONObject.quote(it) }
        val js = """
            (function() {
              window.__horizonProgSpec = {
                bg: ${JSONObject.quote(bg)},
                knob: ${JSONObject.quote(knob)},
                stops: $stopsArray
              };
              if (window.__horizonApplyProgress) window.__horizonApplyProgress(true);
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun openSearch(webView: WebView?) {
        val wv = webView ?: return
        val js = """
            (function() {
              const box = document.querySelector('ytmusic-search-box');
              if (box) {
                box.setAttribute('opened', '');
                try { box.opened = true; } catch (e) {}
                const trigger = box.querySelector('#placeholder, .search-icon, tp-yt-paper-icon-button, button');
                if (trigger) trigger.click();
                setTimeout(function() {
                  const input = box.querySelector('input#input, input[type="text"], input');
                  if (input) {
                    input.focus();
                    input.click();
                  }
                }, 120);
                return;
              }
              const navSearch = document.querySelector('ytmusic-nav-bar [aria-label*="Search" i]');
              if (navSearch) {
                navSearch.click();
                return;
              }
              window.location.href = 'https://music.youtube.com/search';
            })();
        """.trimIndent()
        wv.post {
            wv.requestFocus()
            wv.evaluateJavascript(js, null)
        }
    }

    fun setRuntimeFlags(webView: WebView?, foreground: Boolean, studioOpen: Boolean) {
        val wv = webView ?: return
        wv.post {
            wv.evaluateJavascript(
                "window.__horizonAppForeground = $foreground; window.__horizonStudioOpen = $studioOpen;",
                null,
            )
        }
    }

    fun sendMediaControl(webView: WebView?, action: String, value: Double? = null) {
        val wv = webView ?: return
        val quotedAction = JSONObject.quote(action)
        val arg = value?.toString() ?: "null"
        wv.post {
            wv.evaluateJavascript("if (window.__horizonControl) window.__horizonControl($quotedAction, $arg);", null)
        }
    }

    /**
     * Auto-plays the top matching track on the current YouTube Music search page and
     * seeks to [resumeSec] once audio starts playing (for Horizon Connect "Play Here" handoff).
     */
    fun triggerHandoffAutoPlay(webView: WebView?, targetTitle: String, resumeSec: Double) {
        val wv = webView ?: return
        val quotedTitle = JSONObject.quote(targetTitle)
        val targetPos = resumeSec.coerceAtLeast(0.0)
        val js = """
            (function() {
              const targetTitle = $quotedTitle.toLowerCase();
              const targetPos = $targetPos;
              if (window.__horizonHandoffTimer) {
                clearInterval(window.__horizonHandoffTimer);
                window.__horizonHandoffTimer = null;
              }
              let clicked = false;
              let seeked = false;
              let attempts = 0;

              function getActiveVideo() {
                const list = Array.from(document.querySelectorAll('video, audio'));
                return list.find(v => Number.isFinite(v.duration) && v.duration > 0) || list[0] || null;
              }

              window.__horizonHandoffTimer = setInterval(function() {
                attempts += 1;
                if (attempts > 45) {
                  clearInterval(window.__horizonHandoffTimer);
                  window.__horizonHandoffTimer = null;
                  return;
                }

                if (!clicked) {
                  // Prefer the Top Result Play button, then the first Songs shelf item Play button
                  const playBtn =
                    document.querySelector('ytmusic-card-shelf-renderer ytmusic-play-button-renderer') ||
                    document.querySelector('ytmusic-card-shelf-renderer button[aria-label*="Play" i]') ||
                    document.querySelector('ytmusic-shelf-renderer ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer') ||
                    document.querySelector('ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer') ||
                    document.querySelector('ytmusic-responsive-list-item-renderer .title-column a, ytmusic-responsive-list-item-renderer a[href*="watch"]');

                  if (playBtn) {
                    clicked = true;
                    playBtn.click();
                  }
                  return;
                }

                if (clicked && !seeked) {
                  const v = getActiveVideo();
                  if (v && v.readyState >= 2 && Number.isFinite(v.duration) && v.duration > 1) {
                    if (targetPos > 2 && targetPos < v.duration - 2) {
                      try { v.currentTime = targetPos; } catch (e) {}
                    }
                    if (v.paused) {
                      v.play().catch(function() {});
                    }
                    seeked = true;
                    clearInterval(window.__horizonHandoffTimer);
                    window.__horizonHandoffTimer = null;
                  }
                }
              }, 350);
            })();
        """.trimIndent()
        wv.post {
            wv.evaluateJavascript(js, null)
        }
    }
}
