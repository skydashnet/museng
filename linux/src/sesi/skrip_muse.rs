use crate::inti::model::ModeAutoApprove;

pub const TEMPLATE_AUTO_APPROVE: &str =
    include_str!("../../../android/app/src/main/assets/auto-approve.js");

pub const SKRIP_BRIDGE_LINUX: &str = r#"
(function() {
    if (window.MuseUnduhBridge) return;
    window.MuseUnduhBridge = {
        simpanDataMuse: function(metaJson, avatarDataUrl) {
            try {
                if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.museBridge) {
                    window.webkit.messageHandlers.museBridge.postMessage(JSON.stringify({
                        jenis: 'resource',
                        metaJson: String(metaJson || '{}'),
                        avatarDataUrl: String(avatarDataUrl || '')
                    }));
                }
            } catch (_) {}
        },
        hasilChatKantor: function(requestId, sukses, teks, galat) {
            try {
                if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.museBridge) {
                    window.webkit.messageHandlers.museBridge.postMessage(JSON.stringify({
                        jenis: 'chatKantor',
                        requestId: String(requestId || ''),
                        sukses: Boolean(sukses),
                        teks: String(teks || ''),
                        galat: String(galat || '')
                    }));
                }
            } catch (_) {}
        },
        simpanDariBase64: function() {}
    };
})();
"#;

pub fn buat_skrip_auto_approve(mode: ModeAutoApprove) -> String {
    let aktif = if mode != ModeAutoApprove::Mati { "true" } else { "false" };
    let penuh = if mode == ModeAutoApprove::Penuh { "true" } else { "false" };
    TEMPLATE_AUTO_APPROVE
        .replace("__MUSE_AUTO_APPROVE_INITIAL__", aktif)
        .replace("__MUSE_AUTO_APPROVE_FULL__", penuh)
}

pub const SKRIP_LINGKUNGAN_PROXY: &str = r#"
(function() {
    try {
        Object.defineProperty(navigator, 'language', { get: function() { return 'en-US'; }, configurable: true });
        Object.defineProperty(navigator, 'languages', { get: function() { return ['en-US', 'en']; }, configurable: true });
    } catch (e) {}
    try {
        var OrigRTC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
        if (OrigRTC) {
            var WrappedRTC = function(cfg, constraints) {
                var aman = cfg ? Object.assign({}, cfg) : {};
                aman.iceTransportPolicy = 'relay';
                return new OrigRTC(aman, constraints);
            };
            WrappedRTC.prototype = OrigRTC.prototype;
            if (window.RTCPeerConnection) window.RTCPeerConnection = WrappedRTC;
            if (window.webkitRTCPeerConnection) window.webkitRTCPeerConnection = WrappedRTC;
        }
    } catch (e) {}
})();
"#;

pub const SKRIP_CEK_SESI_DOKUMEN: &str = r#"
(function() {
    try {
        if (!window.__museRafInstalled && typeof window.requestAnimationFrame === 'function') {
            window.__museRafInstalled = true;
            var origRaf = window.requestAnimationFrame.bind(window);
            var origCancel = window.cancelAnimationFrame ? window.cancelAnimationFrame.bind(window) : null;
            var nextRafId = 1;
            var rafTimers = new Map();
            var rafNatives = new Map();
            window.requestAnimationFrame = function(cb) {
                if (typeof cb !== 'function') return 0;
                var id = nextRafId++;
                if (document.visibilityState === 'hidden') {
                    var tidHidden = setTimeout(function() { rafTimers.delete(id); cb(performance.now()); }, 32);
                    rafTimers.set(id, tidHidden);
                    return id;
                }
                var fired = false;
                var runRaf = function(ts) {
                    if (fired) return;
                    fired = true;
                    var t = rafTimers.get(id);
                    if (t !== undefined) { clearTimeout(t); rafTimers.delete(id); }
                    var n = rafNatives.get(id);
                    if (n !== undefined) { rafNatives.delete(id); if (origCancel) origCancel(n); }
                    cb(ts);
                };
                var tid = setTimeout(function() { runRaf(performance.now()); }, 64);
                rafTimers.set(id, tid);
                var nid = origRaf(function(ts) { runRaf(ts); });
                rafNatives.set(id, nid);
                return id;
            };
            window.cancelAnimationFrame = function(id) {
                if (rafTimers.has(id)) { clearTimeout(rafTimers.get(id)); rafTimers.delete(id); }
                if (rafNatives.has(id)) {
                    var nid = rafNatives.get(id);
                    rafNatives.delete(id);
                    if (origCancel) origCancel(nid);
                } else if (origCancel) {
                    origCancel(id);
                }
            };
        }
    } catch (e) {}

    try {
        if (location.protocol !== 'https:' || window !== window.top) return;
        if (window.__museQuotaRuntimeInstalled) return;
        window.__museQuotaRuntimeInstalled = true;

        var initHost = (location.hostname || '').toLowerCase();
        var isMuseHost = initHost === 'muse.ai' || initHost.endsWith('.muse.ai');
        var origFetch = window.fetch;
        var authCheck = window.__museAuthCheck || { status: 'unknown', reason: '', checkedAt: 0, inflight: false };
        window.__museAuthCheck = authCheck;

        var triggerBridgeSync = function() {
            setTimeout(function() {
                if (typeof window.__museKirimSync === 'function') window.__museKirimSync();
            }, 120);
        };

        var markAuthInvalid = function(reason) {
            authCheck.status = 'invalid';
            authCheck.reason = String(reason || 'unauthorized');
            authCheck.checkedAt = Date.now();
            window.__museQuotaDetail = null;
            triggerBridgeSync();
        };

        var markAuthOk = function() {
            authCheck.status = 'ok';
            authCheck.reason = '';
            authCheck.checkedAt = Date.now();
        };

        var saveDetail = function(detail) {
            if (!detail || !detail.planLabel) return;
            window.__museQuotaDetail = detail;
            window.__museQuotaDetailAt = Date.now();
            triggerBridgeSync();
        };

        var mapMuseSub = function(node) {
            if (!node || typeof node !== 'object') return null;
            var s = (node.subscription && typeof node.subscription === 'object' && node.subscription.usage) ? node.subscription : node;
            var u = s.usage;
            if (!u || typeof u !== 'object') return null;
            if (!('state' in u) && !('percentUsed' in u) && !('percent_used' in u) && !('quotaStatus' in u) && !('quota_status' in u)) return null;
            var subType = s.subscriptionType || s.subscription_type || '';
            var tierName = (s.tier && typeof s.tier.name === 'string' && s.tier.name.trim()) || '';
            var planLabel = (typeof s.usageRowLabel === 'string' && s.usageRowLabel.trim())
                || (typeof s.usage_row_label === 'string' && s.usage_row_label.trim())
                || tierName
                || (subType === 'PAID' ? 'Paid plan' : subType === 'FREE' ? 'Free plan' : 'Weekly');
            var rawPct = typeof u.percentUsed === 'number' ? u.percentUsed : u.percent_used;
            var qStatus = u.quotaStatus || u.quota_status || '';
            var planUsedPercent = null;
            if (u.state !== 'UNLIMITED' && typeof rawPct === 'number' && Number.isFinite(rawPct)) {
                planUsedPercent = Math.max(0, Math.min(100, Math.round(rawPct)));
            } else if (qStatus === 'DEPLETED') {
                planUsedPercent = 100;
            }
            var rawVal = (typeof s.usageRowValueLabel === 'string' && s.usageRowValueLabel.trim())
                || (typeof s.usage_row_value_label === 'string' && s.usage_row_value_label.trim())
                || '';
            var planValue = rawVal || (u.state === 'UNLIMITED'
                ? 'Unlimited'
                : planUsedPercent !== null
                    ? (planUsedPercent + '% used')
                    : qStatus === 'DEPLETED' ? 'Habis' : qStatus === 'LOW' ? 'Rendah' : 'Cukup');
            var planSubtext = (typeof s.statusSubtitle === 'string' && s.statusSubtitle.trim())
                || (typeof s.usageRowFooter === 'string' && s.usageRowFooter.trim())
                || '';
            if (!planSubtext) {
                var rawReset = u.resetsAt != null ? u.resetsAt : u.resets_at;
                if (typeof rawReset === 'number' && rawReset > 1000000000) {
                    var d = new Date(rawReset > 100000000000 ? rawReset : rawReset * 1000);
                    if (!Number.isNaN(d.getTime())) planSubtext = 'Resets on ' + (d.getMonth() + 1) + '/' + d.getDate();
                }
            }
            var topupVal = (typeof s.topupRowValueLabel === 'string' && s.topupRowValueLabel.trim()) || '';
            var topupBal = typeof s.topupBalance === 'number'
                ? s.topupBalance
                : (typeof s.topup_balance === 'number' ? s.topup_balance : null);
            var topupTot = typeof s.topupTotal === 'number'
                ? s.topupTotal
                : (typeof s.topup_total === 'number' ? s.topup_total : null);
            var formatTokenPendek = function(n) {
                if (typeof n !== 'number' || !Number.isFinite(n) || n < 0) return '';
                if (n >= 1000000000) {
                    var b = n / 1000000000;
                    return (Math.abs(b - Math.round(b)) < 0.05 ? Math.round(b) : Number(b.toFixed(1))) + ' B';
                }
                if (n >= 1000000) {
                    var m = n / 1000000;
                    return (Math.abs(m - Math.round(m)) < 0.05 ? Math.round(m) : Number(m.toFixed(1))) + ' M';
                }
                if (n >= 1000) {
                    var k = n / 1000;
                    return (Math.abs(k - Math.round(k)) < 0.05 ? Math.round(k) : Number(k.toFixed(1))) + ' K';
                }
                return String(Math.round(n));
            };
            var extraLabel = '';
            var extraValue = '';
            var extraUsedPercent = null;
            var extraTotalToken = '';
            var extraRemainingToken = '';
            if (topupVal || (typeof topupTot === 'number' && topupTot > 0)) {
                extraLabel = (typeof s.topupRowLabel === 'string' && s.topupRowLabel.trim()) || 'Extra';
                var mTok = topupVal ? topupVal.match(/([\d.,]+)\s*([kmb])/i) : null;
                var mp = topupVal ? topupVal.match(/(\d{1,3})\s*%/) : null;
                if (mp) extraUsedPercent = Math.max(0, Math.min(100, parseInt(mp[1], 10)));
                if (mTok) {
                    var nUi = parseFloat(mTok[1].replace(/,/g, ''));
                    var uUi = mTok[2].toUpperCase();
                    var mulUi = uUi === 'B' ? 1000000000 : uUi === 'M' ? 1000000 : 1000;
                    if (Number.isFinite(nUi) && nUi >= 0) {
                        var remUi = nUi * mulUi;
                        extraRemainingToken = formatTokenPendek(remUi);
                        var totUi = (extraUsedPercent !== null && extraUsedPercent > 0 && extraUsedPercent < 100)
                            ? remUi / ((100 - extraUsedPercent) / 100)
                            : remUi;
                        extraTotalToken = formatTokenPendek(totUi);
                    }
                } else if (typeof topupTot === 'number' && topupTot > 0 && typeof topupBal === 'number') {
                    if (extraUsedPercent === null) {
                        extraUsedPercent = Math.max(0, Math.min(100, Math.round(((topupTot - topupBal) / topupTot) * 100)));
                    }
                    if (topupTot >= 1000 || /token/i.test(topupVal)) {
                        extraTotalToken = formatTokenPendek(topupTot);
                        extraRemainingToken = formatTokenPendek(Math.max(0, topupBal));
                    }
                }
                extraValue = topupVal || (extraUsedPercent !== null ? (extraUsedPercent + '% used') : '');
            }
            return {
                planLabel: planLabel,
                planValue: planValue,
                planSubtext: planSubtext,
                planUsedPercent: planUsedPercent,
                extraLabel: extraLabel,
                extraValue: extraValue,
                extraUsedPercent: extraUsedPercent,
                extraTotalToken: extraTotalToken,
                extraRemainingToken: extraRemainingToken
            };
        };

        var SKIP_KEYS = new Set([
            'messages', 'message', 'conversation', 'conversations', 'turns', 'history', 'content', 'contents',
            'prompt', 'prompts', 'choices', 'parts', 'examples', 'samples', 'suggestions', 'tool_calls', 'toolCalls',
            'delta', 'deltas', 'integrations', 'integration', 'connectors', 'connector', 'connected_accounts',
            'connectedAccounts', 'linked_accounts', 'linkedAccounts', 'third_party_accounts', 'thirdPartyAccounts',
            'oauth_accounts', 'oauthAccounts', 'external_accounts', 'externalAccounts', 'mailboxes', 'mailbox',
            'mail_accounts', 'mailAccounts', 'connections', 'connection', 'apps', 'tools', 'plugins', 'mcp'
        ]);

        var inspectNode = function(node, depth, skipSub) {
            if (!node || typeof node !== 'object' || depth > 10) return;
            if (Array.isArray(node)) {
                for (var i = 0; i < node.length && i < 30; i++) inspectNode(node[i], depth + 1, skipSub);
                return;
            }
            var nextSkip = Boolean(skipSub);
            if (!nextSkip) {
                var mapped = mapMuseSub(node);
                if (mapped) { saveDetail(mapped); nextSkip = true; }
            }
            var keys = Object.keys(node);
            for (var kIdx = 0; kIdx < keys.length && kIdx < 40; kIdx++) {
                var k = keys[kIdx];
                if (SKIP_KEYS.has(k)) continue;
                var v = node[k];
                if (v && typeof v === 'object') inspectNode(v, depth + 1, nextSkip);
            }
        };

        var inspectText = function(txt) {
            if (typeof txt !== 'string' || txt.length < 2 || txt.length > 600000) return;
            if (!/percent_used|percentUsed|quota_status|quotaStatus|usage_row_value_label|usageRowValueLabel|topup_balance|topupBalance|usage|subscription|UNLIMITED/i.test(txt)) return;
            try { inspectNode(JSON.parse(txt), 0, false); return; } catch (_) {}
            var lines = txt.split('\n');
            for (var i = 0; i < lines.length && i < 400; i++) {
                var idx = lines[i].indexOf(':');
                if (idx > 0 && idx < 16) {
                    var rest = lines[i].slice(idx + 1).trim();
                    if (rest.startsWith('{') || rest.startsWith('[')) {
                        try { inspectNode(JSON.parse(rest), 0, false); } catch (_) {}
                    }
                }
            }
        };

        var scanTpChunk = function(chunk) {
            if (!Array.isArray(chunk)) return;
            for (var i = 0; i < chunk.length; i++) {
                var item = chunk[i];
                if (Array.isArray(item)) { scanTpChunk(item); continue; }
                if (typeof item === 'function') {
                    var src = '';
                    try { src = Function.prototype.toString.call(item); } catch (_) { continue; }
                    if (src.indexOf('fetchSubscriptionAction') >= 0) {
                        var mAct = src.match(/createServerReference\)\("([0-9a-f]{32,64})"[^)]*"fetchSubscriptionAction"\)/);
                        if (mAct) window.__museSubActionId = mAct[1];
                        if (i > 0 && typeof chunk[i - 1] === 'number') window.__museSubModId = chunk[i - 1];
                    }
                    if (src.indexOf('preloadHatchSettingsData') >= 0) {
                        var mPre = src.match(/\.A\((\d+)\)\.then\(\(\{preloadHatchSettingsData\b/);
                        if (mPre) window.__musePreloadModId = parseInt(mPre[1], 10);
                    }
                }
            }
        };

        if (isMuseHost) {
            try {
                var tpArr = Array.isArray(globalThis.TURBOPACK) ? globalThis.TURBOPACK : [];
                tpArr.forEach(scanTpChunk);
                var tpRuntime = (!Array.isArray(globalThis.TURBOPACK) && globalThis.TURBOPACK) ? globalThis.TURBOPACK : null;
                if (tpRuntime && typeof tpRuntime.push === 'function') {
                    var origObjPush = tpRuntime.push.bind(tpRuntime);
                    tpRuntime.push = function() {
                        var items = Array.prototype.slice.call(arguments);
                        items.forEach(scanTpChunk);
                        return origObjPush.apply(null, items);
                    };
                } else {
                    Object.defineProperty(globalThis, 'TURBOPACK', {
                        configurable: true,
                        enumerable: true,
                        get: function() { return tpRuntime || tpArr; },
                        set: function(val) {
                            if (val && typeof val === 'object' && !Array.isArray(val) && typeof val.push === 'function') {
                                var origPush = val.push.bind(val);
                                val.push = function() {
                                    var items = Array.prototype.slice.call(arguments);
                                    items.forEach(scanTpChunk);
                                    return origPush.apply(null, items);
                                };
                                tpRuntime = val;
                                setTimeout(function() {
                                    if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(false);
                                }, 1200);
                            } else {
                                tpRuntime = val;
                            }
                        }
                    });
                }
            } catch (_) {}

            window.__museVerifySession = async function(force) {
                if (authCheck.inflight) return;
                if (!force && authCheck.checkedAt && Date.now() - authCheck.checkedAt < 12000) return;
                var fetchFn = typeof origFetch === 'function' ? origFetch : window.fetch;
                if (typeof fetchFn !== 'function') return;
                authCheck.inflight = true;
                try {
                    var r1 = await fetchFn.call(window, '/api/client-version', { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } });
                    if (r1 && r1.status === 401) { markAuthInvalid('client_version_401'); return; }
                    if (r1 && r1.ok) {
                        var r2 = await fetchFn.call(window, '/api/auth/check', { method: 'POST', credentials: 'include', cache: 'no-store', headers: { Accept: 'application/json' } });
                        if (r2 && (r2.status === 401 || r2.status === 403)) { markAuthInvalid('auth_check_' + r2.status); return; }
                        if (r2 && r2.ok) { try { r2.clone().text().then(inspectText).catch(function() {}); } catch (_) {} markAuthOk(); return; }
                    }
                    authCheck.checkedAt = Date.now();
                } catch (_) { authCheck.checkedAt = Date.now(); }
                finally { authCheck.inflight = false; }
            };

            window.__museRefreshBackendQuota = async function(force) {
                if (window.__museQuotaInflight) return;
                if (!force && window.__museQuotaFetchedAt && Date.now() - window.__museQuotaFetchedAt < 90000) return;
                var tpGlobal = globalThis.TURBOPACK;
                if (!tpGlobal || Array.isArray(tpGlobal) || typeof tpGlobal.push !== 'function') return;
                window.__museQuotaInflight = true;
                try {
                    if (!window.__museTp) {
                        tpGlobal.push(['__muse_init__', 999999991, function(ctx) { window.__museTp = ctx; }]);
                        tpGlobal.push(['__muse_run__', { otherChunks: [], runtimeModuleIds: [999999991] }]);
                    }
                    var tp = window.__museTp;
                    if (!tp) return;
                    if (!window.__museSubModId && !window.__musePreloadModId && !window.__museScriptsScanned) {
                        window.__museScriptsScanned = true;
                        var scripts = Array.from(document.querySelectorAll('script[src*="/_next/static/"]'));
                        for (var si = 0; si < scripts.length; si++) {
                            var sc = scripts[si];
                            if (!sc.src) continue;
                            try {
                                var txt = await origFetch.call(window, sc.src, { cache: 'force-cache' }).then(function(r) { return r.text(); });
                                var mPre = txt.match(/\.A\((\d+)\)\.then\(\(\{preloadHatchSettingsData\b/);
                                if (mPre) window.__musePreloadModId = parseInt(mPre[1], 10);
                                var mAct = txt.match(/createServerReference\)\("([0-9a-f]{32,64})"[^)]*"fetchSubscriptionAction"\)/);
                                if (mAct) window.__museSubActionId = mAct[1];
                                if (window.__musePreloadModId && window.__museSubActionId) break;
                            } catch (_) {}
                        }
                    }
                    if (!window.__museSubModId && window.__musePreloadModId && typeof tp.A === 'function') {
                        await tp.A(window.__musePreloadModId).catch(function() {});
                    }
                    if (window.__museSubModId && typeof tp.i === 'function') {
                        var mod = tp.i(window.__museSubModId);
                        var fn = mod && (mod.f || mod.default || Object.values(mod).find(function(x) { return typeof x === 'function'; }));
                        if (typeof fn === 'function') {
                            var res = await fn({ includeAgreement: true });
                            inspectNode(res, 0, true);
                            var mapped = mapMuseSub(res);
                            if (mapped) { markAuthOk(); window.__museQuotaFetchedAt = Date.now(); saveDetail(mapped); return; }
                        }
                    }
                    var callServerFn = null;
                    if (tp.c && typeof tp.c.values === 'function') {
                        var iter = tp.c.values();
                        var step;
                        while (!(step = iter.next()).done) {
                            var m = step.value;
                            if (m && m.exports && typeof m.exports.callServer === 'function') { callServerFn = m.exports.callServer; break; }
                        }
                    }
                    var aid = window.__museSubActionId;
                    if (callServerFn && aid) {
                        var resAct = await callServerFn(aid, [{ includeAgreement: true }]);
                        inspectNode(resAct, 0, true);
                        var mappedAct = mapMuseSub(resAct);
                        if (mappedAct) { markAuthOk(); window.__museQuotaFetchedAt = Date.now(); saveDetail(mappedAct); }
                    }
                } catch (err) {
                    var msg = String(err && (err.message || err));
                    if (/401|403|unauthenticated|unauthorized|authentication required|checkpoint/i.test(msg)) {
                        markAuthInvalid('muse_sub_auth');
                    }
                } finally {
                    window.__museQuotaInflight = false;
                }
            };

            if (typeof origFetch === 'function') {
                var prevFetch = window.fetch;
                window.fetch = function() {
                    var args = arguments;
                    var reqUrl = typeof args[0] === 'string' ? args[0] : (args[0] && args[0].url) || '';
                    var isChatReq = reqUrl.indexOf('/api/chat') >= 0 || reqUrl.indexOf('/api/messages') >= 0;
                    if (isChatReq) {
                        window.__museChatInflight = (window.__museChatInflight || 0) + 1;
                        window.__museLastChatHttpAt = Date.now();
                    }
                    var p = prevFetch.apply(this, args);
                    p.then(function(res) {
                        try {
                            var ct = (res.headers && res.headers.get('content-type')) || '';
                            if (res.status === 401) markAuthInvalid('http_401');
                            else if (res.ok && (reqUrl.indexOf('/api/auth/check') >= 0 || isChatReq)) markAuthOk();
                            if (res.status !== 204 && !ct.includes('event-stream') && !ct.includes('ndjson') && !ct.includes('text/x-component') && (ct.includes('json') || ct.includes('text/plain'))) {
                                res.clone().text().then(inspectText).catch(function() {});
                            }
                            if (isChatReq) {
                                window.__museLastChatHttpAt = Date.now();
                                clearTimeout(window.__musePostChatTimer);
                                window.__musePostChatTimer = setTimeout(function() {
                                    if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(true);
                                }, 8000);
                            }
                        } catch (_) {}
                    }).catch(function() {}).finally(function() {
                        if (isChatReq) {
                            window.__museChatInflight = Math.max(0, (window.__museChatInflight || 1) - 1);
                            window.__museLastChatHttpAt = Date.now();
                        }
                    });
                    return p;
                };
            }

            var OrigWS = window.WebSocket;
            if (typeof OrigWS === 'function') {
                window.WebSocket = new Proxy(OrigWS, {
                    construct: function(target, args, newTarget) {
                        var ws = Reflect.construct(target, args, newTarget);
                        ws.addEventListener('message', function(ev) {
                            window.__museLastWsAt = Date.now();
                            if (typeof ev.data === 'string') inspectText(ev.data);
                        });
                        return ws;
                    }
                });
            }
        }
    } catch (e) {}
})();
"#;

pub const SKRIP_EKSTRAK_RESOURCE: &str = r#"
(function() {
    if (window.__museResourceWatcher) return;
    window.__museResourceWatcher = true;
    var __terakhirHash = '';
    var __terakhirAvatarUrl = '';

    function bacaMeta() {
        try {
            var init = window.__HATCH_GATEWAY_INIT__ || {};
            var htmlAwal = document.documentElement ? document.documentElement.innerHTML : '';
            var vmMatch = htmlAwal.match(/"vmName"\s*:\s*"([a-zA-Z0-9-]{8,64})"/);
            var idVm = init.vmName || (vmMatch ? vmMatch[1] : '');
            var tipeMatch = htmlAwal.match(/"vmType"\s*:\s*"([^"]+)"/);
            var tipeVm = tipeMatch ? tipeMatch[1] : '';

            var statusVm = '';
            var spans = document.querySelectorAll('span, div, button');
            for (var i = 0; i < Math.min(spans.length, 160); i++) {
                var el = spans[i];
                if (el.children.length > 1) continue;
                var txt = (el.textContent || '').trim();
                if (/^(Idle|Running|Active|Waking|Starting|Connecting|Offline|Unavailable|Thinking)$/i.test(txt)) {
                    var r = el.getBoundingClientRect();
                    if (r.top >= 0 && r.top < 260 && r.width > 12) { statusVm = txt; break; }
                }
            }

            var detail = window.__museQuotaDetail || null;
            if (!detail && typeof window.__museRefreshBackendQuota === 'function') {
                window.__museRefreshBackendQuota(false);
            }
            var authSt = (window.__museAuthCheck && window.__museAuthCheck.status) || '';
            var persen = -1, infoReset = '', infoEkstra = '', labelPlan = '', nilaiKuotaPlan = '';
            var labelEkstra = '', persenEkstra = -1, totalTokenEkstra = '', sisaTokenEkstra = '';

            if (detail) {
                labelPlan = detail.planLabel || '';
                nilaiKuotaPlan = detail.planValue || '';
                if (typeof detail.planUsedPercent === 'number' && Number.isFinite(detail.planUsedPercent)) {
                    persen = Math.max(0, Math.min(100, 100 - Math.round(detail.planUsedPercent)));
                }
                infoReset = detail.planSubtext || '';
                labelEkstra = detail.extraLabel || '';
                infoEkstra = detail.extraValue || '';
                if (typeof detail.extraUsedPercent === 'number' && Number.isFinite(detail.extraUsedPercent)) {
                    persenEkstra = Math.max(0, Math.min(100, Math.round(detail.extraUsedPercent)));
                }
                totalTokenEkstra = detail.extraTotalToken || '';
                sisaTokenEkstra = detail.extraRemainingToken || '';
            } else {
                var teksBadan = document.body ? (document.body.innerText || '') : '';
                var mLeft = teksBadan.match(/(\d{1,3})\s*%\s*(?:left|remaining|sisa)/i);
                var mUsed = teksBadan.match(/(\d{1,3})\s*%\s*(?:used|digunakan)/i);
                if (mLeft) persen = Math.max(0, Math.min(100, parseInt(mLeft[1], 10)));
                else if (mUsed) persen = Math.max(0, Math.min(100, 100 - parseInt(mUsed[1], 10)));
                var mReset = teksBadan.match(/(?:Resets?|Reset)\s+[^\n]{3,32}/i);
                infoReset = mReset ? mReset[0].trim() : '';
                var mExtra = teksBadan.match(/(?:Additional|Extra)[^\n]{0,48}/i);
                infoEkstra = mExtra ? mExtra[0].trim() : '';
            }

            var avatarImg = null;
            var imgs = document.querySelectorAll('img');
            var skorTerbaik = 14;
            for (var j = 0; j < imgs.length; j++) {
                var im = imgs[j];
                var src = im.currentSrc || im.src || '';
                if (!src || src.indexOf('logo') >= 0 || src.indexOf('favicon') >= 0 || src.indexOf('.svg') >= 0) continue;
                var alt = (im.alt || '').toLowerCase();
                var cls = (typeof im.className === 'string' ? im.className : '').toLowerCase();
                var isHostAvatar = /googleusercontent|fbcdn|gravatar|twimg|avatars\.|user_avatar|profile/i.test(src);
                var isFileIcon = /\/file|icon|attachment|document|markdown|thumb|badge/i.test(src)
                    || /^(md|pdf|doc|docx|txt|csv|json|zip|png|jpg)$/i.test(alt.trim());
                if (!isHostAvatar && isFileIcon) continue;
                var rect = im.getBoundingClientRect();
                if (rect.width < 20 || rect.height < 20 || rect.width > 160 || rect.height > 160) continue;
                if (rect.width === 0 || rect.height === 0) continue;
                var rasio = rect.width / rect.height;
                if (rasio < 0.75 || rasio > 1.35) continue;
                var br = '';
                try { br = (window.getComputedStyle(im).borderRadius || ''); } catch (_) {}
                var bulatPenuh = br.indexOf('999') >= 0 || br.indexOf('50%') >= 0
                    || (parseFloat(br) >= rect.width * 0.42);
                var skor = 0;
                if (isHostAvatar) skor += 50;
                if (alt.indexOf('avatar') >= 0 || alt.indexOf('profile') >= 0 || cls.indexOf('avatar') >= 0) skor += 30;
                if (bulatPenuh) skor += 18;
                if (rect.top >= 0 && rect.top < 200) skor += 8;
                if (rect.left >= 0 && rect.left < 340 && rect.top > 400) skor += 10;
                if (skor > skorTerbaik) {
                    skorTerbaik = skor;
                    avatarImg = im;
                }
            }
            var avatarUrl = avatarImg ? (avatarImg.currentSrc || avatarImg.src || '') : '';

            var teksAll = document.body ? (document.body.innerText || '') : '';
            var limitVideoAktif = false;
            var infoLimitVideo = '';
            var reVideo = /(video\s+(?:generation\s+)?limit|7[- ]?day\s+video|weekly\s+video\s+limit|reached\s+your\s+video|limit\s+(?:pembuatan\s+|generasi\s+)?video|batas\s+(?:pembuatan\s+|generasi\s+)?video|kuota\s+video\s+habis|视频生成.{0,8}(?:限制|上限|用完)|7\s*天.{0,6}视频|비디오\s*생성\s*(?:한도|제한)|7일.{0,6}비디오)/i;
            var barisAll = teksAll.split('\n');
            for (var bi = 0; bi < barisAll.length && bi < 400; bi++) {
                var bt = barisAll[bi].trim();
                if (bt && bt.length <= 220 && reVideo.test(bt)) {
                    limitVideoAktif = true;
                    infoLimitVideo = bt.slice(0, 120);
                    break;
                }
            }

            var jumlahTugasTerjadwal = 0;
            var mTasks = teksAll.match(/(?:scheduled\s+tasks?|upcoming|goals?)[^\n]{0,20}(\d{1,3})/i);
            if (mTasks) jumlahTugasTerjadwal = parseInt(mTasks[1], 10) || 0;

            var konektorList = [];
            var kamusKonektor = ['WhatsApp', 'Gmail', 'Google Calendar', 'Instagram', 'Slack', 'Shopify', 'Stripe', 'Notion', 'Canva', 'Zoom', 'DoorDash', 'Grubhub', 'Uber Eats'];
            for (var ki = 0; ki < kamusKonektor.length; ki++) {
                var namaK = kamusKonektor[ki];
                if (teksAll.indexOf(namaK) >= 0) konektorList.push(namaK);
            }

            var izinTerdeteksi = '';
            if (/always\s+allow|selalu\s+izinkan/i.test(teksAll)) izinTerdeteksi = 'Always allow';
            else if (/always\s+ask|selalu\s+tanya/i.test(teksAll)) izinTerdeteksi = 'Always ask';

            var interestsIklanAktif = null;
            var switches = document.querySelectorAll('[role="switch"], input[type="checkbox"]');
            for (var si = 0; si < switches.length; si++) {
                var sw = switches[si];
                var wadahSw = sw.closest('label, section, div');
                var teksSw = wadahSw ? (wadahSw.innerText || '') : '';
                if (/interests/i.test(teksSw) && /ads?|iklan|personaliz/i.test(teksSw)) {
                    var ac = sw.getAttribute('aria-checked');
                    if (ac === 'true' || sw.checked === true) interestsIklanAktif = true;
                    else if (ac === 'false' || sw.checked === false) interestsIklanAktif = false;
                    break;
                }
            }

            var mediaTerakhirUrl = '';
            var refSet = window.__museRefUploadSet || {};
            var mediaEls = document.querySelectorAll('video source, video, img');
            for (var mi = mediaEls.length - 1; mi >= 0; mi--) {
                var me = mediaEls[mi];
                var msrc = me.currentSrc || me.src || '';
                if (!msrc || msrc.indexOf('http') !== 0 || refSet[msrc]) continue;
                if (me.tagName === 'IMG') {
                    if (/avatar|profile|logo|favicon|\.svg|googleusercontent|fbcdn|gravatar/i.test(msrc)) continue;
                    var mr = me.getBoundingClientRect();
                    if (mr.width < 180 || mr.height < 140) continue;
                }
                mediaTerakhirUrl = msrc.slice(0, 512);
                break;
            }

            var metaObj = {
                idVm: idVm, tipeVm: tipeVm, statusVm: statusVm, labelPlan: labelPlan,
                nilaiKuotaPlan: nilaiKuotaPlan, persenKuotaMingguan: persen, infoReset: infoReset,
                labelEkstra: labelEkstra, infoEkstra: infoEkstra, persenKuotaEkstra: persenEkstra,
                totalTokenEkstra: totalTokenEkstra, sisaTokenEkstra: sisaTokenEkstra,
                statusAuth: authSt, avatarUrl: avatarUrl,
                limitVideoAktif: limitVideoAktif, infoLimitVideo: infoLimitVideo,
                jumlahTugasTerjadwal: jumlahTugasTerjadwal,
                daftarKonektorTerdeteksi: konektorList,
                izinTerdeteksi: izinTerdeteksi,
                interestsIklanAktif: interestsIklanAktif,
                mediaTerakhirUrl: mediaTerakhirUrl
            };
            var hash = JSON.stringify(metaObj);
            if (hash !== __terakhirHash && window.MuseUnduhBridge) {
                __terakhirHash = hash;
                if (avatarUrl && avatarUrl !== __terakhirAvatarUrl) {
                    __terakhirAvatarUrl = avatarUrl;
                    fetch(avatarUrl, { credentials: 'include' }).then(function(resp) {
                        if (!resp.ok) throw new Error('img');
                        return resp.blob();
                    }).then(function(blob) {
                        if (blob.size > 512000) throw new Error('big');
                        var fr = new FileReader();
                        fr.onloadend = function() {
                            window.MuseUnduhBridge.simpanDataMuse(hash, fr.result || '');
                        };
                        fr.readAsDataURL(blob);
                    }).catch(function() {
                        try {
                            var c = document.createElement('canvas');
                            var w = Math.min(avatarImg.naturalWidth || 96, 160);
                            var h = Math.min(avatarImg.naturalHeight || 96, 160);
                            if (w > 0 && h > 0) {
                                c.width = w; c.height = h;
                                c.getContext('2d').drawImage(avatarImg, 0, 0, w, h);
                                window.MuseUnduhBridge.simpanDataMuse(hash, c.toDataURL('image/png'));
                                return;
                            }
                        } catch (e2) {}
                        window.MuseUnduhBridge.simpanDataMuse(hash, '');
                    });
                } else {
                    window.MuseUnduhBridge.simpanDataMuse(hash, '');
                }
            }
        } catch (e) {}
    }

    window.__museKirimSync = bacaMeta;
    setTimeout(bacaMeta, 1400);
    setInterval(bacaMeta, 4500);
})();
"#;

pub const SKRIP_GUARD_COMPOSER_DAN_SCROLL: &str = r#"
(function() {
    if (window.__museGuardsTerpasang) return;
    window.__museGuardsTerpasang = true;
    window.__museRefUploadSet = window.__museRefUploadSet || {};

    // 1. Reading-History Scroll Guard: cegah auto-scroll paksa saat user sedang membaca ke atas
    var scrollAsli = Element.prototype.scrollIntoView;
    var interaksiTerakhirAt = 0;
    document.addEventListener('pointerdown', function() { interaksiTerakhirAt = Date.now(); }, true);
    document.addEventListener('keydown', function() { interaksiTerakhirAt = Date.now(); }, true);

    function apakahUserMembacaAtas(el) {
        var cur = el ? el.parentElement : null;
        while (cur && cur !== document.documentElement) {
            if (cur.scrollHeight > cur.clientHeight + 120) {
                var jarakBawah = cur.scrollHeight - cur.scrollTop - cur.clientHeight;
                if (jarakBawah > 140) return true;
            }
            cur = cur.parentElement;
        }
        return false;
    }

    if (typeof scrollAsli === 'function') {
        Element.prototype.scrollIntoView = function() {
            var baruKlik = (Date.now() - interaksiTerakhirAt) < 400;
            if (!baruKlik && apakahUserMembacaAtas(this)) {
                return;
            }
            return scrollAsli.apply(this, arguments);
        };
    }

    // 2. Composer Guard (batas 8 MiB + pra-kompresi multi-gambar + isolasi referensi upload)
    var BATAS_BYTE = 8 * 1024 * 1024;
    function tampilkanAlertGuard(pesan) {
        var id = '__muse_guard_toast';
        var el = document.getElementById(id);
        if (!el) {
            el = document.createElement('div');
            el.id = id;
            el.style.cssText = 'position:fixed;bottom:76px;left:50%;transform:translateX(-50%);z-index:2147483646;background:#0B0B0E;color:#F5F0E4;border:2px solid #C81E27;padding:8px 14px;font:700 12px system-ui,sans-serif;box-shadow:3px 3px 0 #C81E27;';
            (document.body || document.documentElement).appendChild(el);
        }
        el.textContent = pesan;
        el.style.display = 'block';
        clearTimeout(el.__t);
        el.__t = setTimeout(function() { el.style.display = 'none'; }, 4200);
    }

    function kompresGambar(file) {
        return new Promise(function(resolve) {
            if (!file.type || file.type.indexOf('image/') !== 0 || file.size < 400 * 1024) {
                resolve(file);
                return;
            }
            var url = URL.createObjectURL(file);
            var img = new Image();
            img.onload = function() {
                URL.revokeObjectURL(url);
                var maks = 1600;
                var w = img.naturalWidth || 1000;
                var h = img.naturalHeight || 1000;
                var skala = Math.min(1, maks / Math.max(w, h));
                var c = document.createElement('canvas');
                c.width = Math.max(1, Math.round(w * skala));
                c.height = Math.max(1, Math.round(h * skala));
                c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
                c.toBlob(function(blob) {
                    if (blob && blob.size < file.size) {
                        resolve(new File([blob], file.name.replace(/\.[^.]+$/, '') + '.jpg', { type: 'image/jpeg' }));
                    } else {
                        resolve(file);
                    }
                }, 'image/jpeg', 0.80);
            };
            img.onerror = function() { URL.revokeObjectURL(url); resolve(file); };
            img.src = url;
        });
    }

    document.addEventListener('change', function(ev) {
        var inp = ev.target;
        if (!inp || inp.tagName !== 'INPUT' || inp.type !== 'file' || inp.__museLewatGuard) return;
        var files = Array.prototype.slice.call(inp.files || []);
        if (files.length === 0) return;
        var total = files.reduce(function(s, f) { return s + (f.size || 0); }, 0);
        for (var ri = 0; ri < files.length; ri++) {
            window.__museRefUploadSet['name:' + files[ri].name] = true;
        }
        if (total <= BATAS_BYTE) return;

        ev.preventDefault();
        ev.stopPropagation();
        ev.stopImmediatePropagation();
        tampilkanAlertGuard('Mengompres gambar agar di bawah batas 8 MiB Muse...');

        Promise.all(files.map(kompresGambar)).then(function(hasil) {
            var totalBaru = hasil.reduce(function(s, f) { return s + (f.size || 0); }, 0);
            if (totalBaru > BATAS_BYTE) {
                inp.value = '';
                tampilkanAlertGuard('Upload ditolak: total ' + (totalBaru / (1024 * 1024)).toFixed(1) + ' MiB melebihi batas 8 MiB.');
                return;
            }
            try {
                var dt = new DataTransfer();
                for (var i = 0; i < hasil.length; i++) dt.items.add(hasil[i]);
                inp.files = dt.files;
                inp.__museLewatGuard = true;
                inp.dispatchEvent(new Event('change', { bubbles: true }));
                setTimeout(function() { inp.__museLewatGuard = false; }, 120);
                tampilkanAlertGuard('Gambar dikompres jadi ' + (totalBaru / (1024 * 1024)).toFixed(1) + ' MiB (siap kirim).');
            } catch (_) {
                tampilkanAlertGuard('Upload terlalu besar (>8 MiB). Kurangi ukuran file.');
            }
        });
    }, true);
})();
"#;

pub const SKRIP_DRIVER_CHAT_MUSE: &str = r#"
(function() {
    if (window.__museDriverChatTerpasang) return;
    window.__museDriverChatTerpasang = true;

    function elemenTerlihat(el) {
        if (!el || el.disabled) return false;
        var st = window.getComputedStyle(el);
        if (!st || st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') < 0.05) return false;
        var r = el.getBoundingClientRect();
        return r.width > 16 && r.height > 12;
    }

    function cariInputChat() {
        var kandidat = Array.from(document.querySelectorAll('textarea, [contenteditable="true"], [role="textbox"]'));
        var terbaik = null;
        var skorTerbaik = -1;
        var h = window.innerHeight || 900;
        for (var i = 0; i < kandidat.length; i++) {
            var el = kandidat[i];
            if (!elemenTerlihat(el)) continue;
            var tipe = (el.getAttribute('type') || '').toLowerCase();
            if (tipe === 'search' || tipe === 'password') continue;
            var ph = (el.getAttribute('placeholder') || el.getAttribute('aria-label') || '').toLowerCase();
            var r = el.getBoundingClientRect();
            var skor = 0;
            if (r.bottom > h * 0.45) skor += 100;
            if (/pesan|message|ask|tanya|chat|prompt|type|kirim/.test(ph)) skor += 80;
            if (el.tagName === 'TEXTAREA') skor += 40;
            skor += Math.min(r.width / 20, 40);
            if (skor > skorTerbaik) { skorTerbaik = skor; terbaik = el; }
        }
        return terbaik;
    }

    function bacaNilaiInput(el) {
        if (!el) return '';
        if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') return (el.value || '');
        return (el.innerText || el.textContent || '');
    }

    function isiInputReact(el, teks) {
        el.focus();
        if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
            var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
            var desc = Object.getOwnPropertyDescriptor(proto, 'value');
            if (desc && typeof desc.set === 'function') desc.set.call(el, teks);
            else el.value = teks;
            try {
                el.dispatchEvent(new InputEvent('input', { bubbles: true, inputType: 'insertText', data: teks }));
            } catch (_) {
                el.dispatchEvent(new Event('input', { bubbles: true }));
            }
            el.dispatchEvent(new Event('change', { bubbles: true }));
        } else {
            try {
                var sel = window.getSelection();
                var range = document.createRange();
                range.selectNodeContents(el);
                sel.removeAllRanges();
                sel.addRange(range);
                document.execCommand('insertText', false, teks);
            } catch (_) {
                el.textContent = teks;
            }
            el.dispatchEvent(new Event('input', { bubbles: true }));
        }
    }

    function cariTombolKirim(elInput) {
        var rInput = elInput.getBoundingClientRect();
        var wadah = elInput.closest('form') || elInput.parentElement;
        for (var step = 0; step < 4 && wadah; step++) {
            var btns = Array.from(wadah.querySelectorAll('button, [role="button"]')).filter(function(b) {
                if (!elemenTerlihat(b)) return false;
                if (b.getAttribute('aria-disabled') === 'true') return false;
                var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
                if (/attach|lampir|upload|mic|voice|suara|record|rekam|stop|henti|cancel|batal|plus|add|menu/.test(label)) return false;
                return true;
            });
            var eksplicit = btns.find(function(b) {
                var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
                var tp = (b.getAttribute('type') || '').toLowerCase();
                return tp === 'submit' || /send|kirim|submit/.test(label);
            });
            if (eksplicit) return eksplicit;
            var kanan = btns.filter(function(b) {
                var rb = b.getBoundingClientRect();
                return rb.left >= rInput.right - 90 && rb.bottom >= rInput.top - 40 && rb.top <= rInput.bottom + 40;
            });
            if (kanan.length > 0) {
                kanan.sort(function(a, b) { return b.getBoundingClientRect().right - a.getBoundingClientRect().right; });
                return kanan[0];
            }
            wadah = wadah.parentElement;
        }
        return null;
    }

    function picuEnter(elInput) {
        var evOpts = { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true };
        elInput.dispatchEvent(new KeyboardEvent('keydown', evOpts));
        elInput.dispatchEvent(new KeyboardEvent('keypress', evOpts));
        elInput.dispatchEvent(new KeyboardEvent('keyup', evOpts));
    }

    function cariTombolStop() {
        var h = window.innerHeight || 900;
        var btns = Array.from(document.querySelectorAll('button, [role="button"]'));
        return btns.find(function(b) {
            if (!elemenTerlihat(b)) return false;
            var r = b.getBoundingClientRect();
            if (r.top < h * 0.35) return false;
            var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
            return /\b(stop|henti|hentikan|cancel|batal|interrupt)\b/.test(label);
        }) || null;
    }

    function kumpulkanFeedTeks(elInput) {
        var mainEl = document.querySelector('main') || document.body;
        var rInput = elInput ? elInput.getBoundingClientRect() : null;
        var batasBawah = rInput ? (rInput.top - 6) : ((window.innerHeight || 900) - 90);
        var batasAtas = 58;
        var spesifik = Array.from(mainEl.querySelectorAll('article, [data-message-author-role], [data-role], [class*="message"], [class*="prose"], [class*="markdown"]'));
        var kandidat = spesifik.length > 0 ? spesifik : Array.from(mainEl.querySelectorAll('main > div > div'));
        var hasil = [];
        var dilihat = new Set();
        for (var i = 0; i < kandidat.length; i++) {
            var el = kandidat[i];
            if (elInput && (el === elInput || el.contains(elInput) || elInput.contains(el))) continue;
            var r = el.getBoundingClientRect();
            if (r.height < 14 || r.width < 40) continue;
            if (r.bottom < batasAtas || r.top > batasBawah) continue;
            var parentMasuk = false;
            for (var j = 0; j < hasil.length; j++) {
                if (hasil[j].el.contains(el)) { parentMasuk = true; break; }
            }
            if (parentMasuk) continue;
            var txt = (el.innerText || '').trim();
            if (!txt || txt.length < 2) continue;
            if (!dilihat.has(txt)) { dilihat.add(txt); hasil.push({ el: el, text: txt, top: r.top }); }
        }
        if (hasil.length === 0) {
            var raw = (mainEl.innerText || '').trim();
            return raw ? [{ text: raw, top: 100 }] : [];
        }
        hasil.sort(function(a, b) { return a.top - b.top; });
        return hasil.map(function(x) { return { text: x.text, top: x.top }; });
    }

    function ambilTeksUtama() {
        var mainEl = document.querySelector('main') || document.body;
        return (mainEl ? (mainEl.innerText || '') : '').trim();
    }

    function bersihkanBalasanAsisten(kandidat, promptTeks) {
        var clean = (kandidat || '').trim();
        var pTrim = (promptTeks || '').trim();
        if (!clean || clean === pTrim) return '';
        if (pTrim && clean.indexOf(pTrim) >= 0) {
            var parts = clean.split(pTrim);
            var ekor = (parts[parts.length - 1] || '').trim();
            if (ekor.length >= 2) clean = ekor;
        }
        return clean.replace(/^(?:Salin|Copy|Regenerate|Ulangi|Like|Dislike|Edit)\s*$/gim, '').trim();
    }

    function ekstrakPenandaPrompt(promptTeks) {
        var baris = String(promptTeks || '').split(/\r?\n/).map(function(s) { return s.trim(); }).filter(function(s) { return s.length >= 10; });
        if (baris.length === 0) {
            var pendek = String(promptTeks || '').trim();
            return pendek ? [pendek] : [];
        }
        var daftar = [baris[0].slice(0, 42)];
        if (baris.length > 1) daftar.push(baris[baris.length - 1].slice(0, 42));
        return daftar;
    }

    function cocokPenandaPrompt(teks, daftarPenanda) {
        var norm = (teks || '').replace(/\s+/g, ' ').trim();
        for (var i = 0; i < daftarPenanda.length; i++) {
            var p = daftarPenanda[i].replace(/\s+/g, ' ').trim();
            if (p.length >= 8 && norm.indexOf(p) >= 0) return true;
        }
        return false;
    }

    function apakahTeksOnboarding(teks) {
        var low = (teks || '').toLowerCase();
        return /tip \d\s*:|kamu bisa mengubah penampilanku|coba kasih aku kacamata hitam|change my appearance/.test(low);
    }

    window.__museKantorBatalToken = 0;

    window.__museKantorKirimDanPantau = function(reqId, promptTeks, autoApproveAktif) {
        var tokenSesi = ++window.__museKantorBatalToken;
        var timerId = null;

        function selesai(ok, teks, err) {
            if (timerId) { clearInterval(timerId); timerId = null; }
            if (window.MuseUnduhBridge && typeof window.MuseUnduhBridge.hasilChatKantor === 'function') {
                window.MuseUnduhBridge.hasilChatKantor(reqId, Boolean(ok), String(teks || ''), String(err || ''));
            }
        }

        var mulaiAt = Date.now();
        var feedSigSebelumnya = '';
        var feedStabilSejak = 0;

        function tungguSiap() {
            if (tokenSesi !== window.__museKantorBatalToken) return;
            if (window.__museAuthCheck && window.__museAuthCheck.status === 'invalid') {
                selesai(false, '', 'Sesi akun perlu login ulang.');
                return;
            }
            if (document.readyState !== 'complete' && Date.now() - mulaiAt < 12000) {
                setTimeout(tungguSiap, 450);
                return;
            }
            var elInput = cariInputChat();
            if (!elInput) {
                if (Date.now() - mulaiAt > 20000) {
                    selesai(false, '', 'Kotak input chat Muse tidak ditemukan pada halaman ini.');
                    return;
                }
                setTimeout(tungguSiap, 500);
                return;
            }
            if ((window.__museChatInflight || 0) > 0 || cariTombolStop()) {
                if (Date.now() - mulaiAt > 30000) {
                    selesai(false, '', 'Sesi Muse masih sibuk memproses chat sebelumnya.');
                    return;
                }
                feedStabilSejak = 0;
                setTimeout(tungguSiap, 700);
                return;
            }

            var preFeed = kumpulkanFeedTeks(elInput);
            var sigSekarang = preFeed.length + '|' + (preFeed.length > 0 ? preFeed[preFeed.length - 1].text.slice(-80) : '');
            var now = Date.now();
            if (sigSekarang !== feedSigSebelumnya || feedStabilSejak === 0) {
                feedSigSebelumnya = sigSekarang;
                feedStabilSejak = now;
            }
            var netDiamAwal = window.__museLastChatHttpAt ? (now - window.__museLastChatHttpAt) : 99999;
            var wsDiamAwal = window.__museLastWsAt ? (now - window.__museLastWsAt) : 99999;
            if ((now - feedStabilSejak < 1800 || netDiamAwal < 1500 || wsDiamAwal < 1000) && (now - mulaiAt < 10000)) {
                setTimeout(tungguSiap, 450);
                return;
            }

            var preFeedTexts = preFeed.map(function(x) { return x.text; });
            var preLen = ambilTeksUtama().length;
            var daftarPenanda = ekstrakPenandaPrompt(promptTeks);

            isiInputReact(elInput, promptTeks);
            setTimeout(function() {
                if (tokenSesi !== window.__museKantorBatalToken) return;
                var kirimAt = Date.now();
                var btn = cariTombolKirim(elInput);
                if (btn) btn.click(); else picuEnter(elInput);

                setTimeout(function() {
                    if (tokenSesi !== window.__museKantorBatalToken) return;
                    if (bacaNilaiInput(elInput).trim().length > 0 && (window.__museChatInflight || 0) === 0) {
                        var btn2 = cariTombolKirim(elInput);
                        if (btn2) btn2.click(); else picuEnter(elInput);
                    }

                    var teksTerakhir = '';
                    var ubahTerakhirAt = kirimAt;
                    var pernahAktifJaringan = false;

                    timerId = setInterval(function() {
                        if (tokenSesi !== window.__museKantorBatalToken) { clearInterval(timerId); return; }
                        if (window.__museAuthCheck && window.__museAuthCheck.status === 'invalid') {
                            selesai(false, '', 'Sesi akun kedaluwarsa saat bekerja.');
                            return;
                        }
                        if (autoApproveAktif && typeof window.__museScanAutoApprove === 'function') {
                            try { window.__museScanAutoApprove(); } catch (_) {}
                        }
                        var inflight = window.__museChatInflight || 0;
                        var stopBtn = cariTombolStop();
                        if (inflight > 0 || stopBtn || (window.__museLastChatHttpAt || 0) > kirimAt || (window.__museLastWsAt || 0) > kirimAt) {
                            pernahAktifJaringan = true;
                        }

                        var nowFeed = kumpulkanFeedTeks(elInput);
                        var idxPrompt = -1;
                        for (var pi = 0; pi < nowFeed.length; pi++) {
                            var tPromptCheck = nowFeed[pi].text;
                            if (preFeedTexts.indexOf(tPromptCheck) < 0 && cocokPenandaPrompt(tPromptCheck, daftarPenanda)) {
                                idxPrompt = pi;
                            }
                        }
                        if (idxPrompt >= 0) pernahAktifJaringan = true;

                        var baruBlok = [];
                        var mulaiIdx = idxPrompt >= 0 ? (idxPrompt + 1) : 0;
                        for (var idx = mulaiIdx; idx < nowFeed.length; idx++) {
                            var t = nowFeed[idx].text;
                            if (preFeedTexts.indexOf(t) >= 0) continue;
                            if (cocokPenandaPrompt(t, daftarPenanda) && t.length <= promptTeks.length + 60) continue;
                            var b = bersihkanBalasanAsisten(t, promptTeks);
                            if (!b || b.length < 2) continue;
                            if (idxPrompt < 0 && apakahTeksOnboarding(b)) continue;
                            baruBlok.push(b);
                        }

                        var kandidat = '';
                        if (baruBlok.length > 0) {
                            kandidat = baruBlok[baruBlok.length - 1];
                        } else if (pernahAktifJaringan) {
                            var nowFull = ambilTeksUtama();
                            if (nowFull.length > preLen) {
                                var potong = nowFull.slice(Math.max(0, preLen - 24));
                                var bersihPotong = bersihkanBalasanAsisten(potong, promptTeks);
                                if (bersihPotong && !apakahTeksOnboarding(bersihPotong)) kandidat = bersihPotong;
                            }
                        }

                        if (kandidat && pernahAktifJaringan && kandidat !== teksTerakhir) {
                            teksTerakhir = kandidat;
                            ubahTerakhirAt = Date.now();
                        }

                        var nowPoll = Date.now();
                        var diamMs = nowPoll - ubahTerakhirAt;
                        var wsDiamMs = window.__museLastWsAt ? (nowPoll - window.__museLastWsAt) : 99999;
                        var netDiamMs = window.__museLastChatHttpAt ? (nowPoll - window.__museLastChatHttpAt) : 99999;

                        if (pernahAktifJaringan && teksTerakhir.length > 0 && inflight === 0 && !stopBtn && diamMs >= 2800 && netDiamMs >= 1800 && wsDiamMs >= 1200) {
                            selesai(true, teksTerakhir, '');
                            return;
                        }
                        if (nowPoll - kirimAt > 170000) {
                            if (pernahAktifJaringan && teksTerakhir.length > 0) selesai(true, teksTerakhir, '');
                            else selesai(false, '', 'Batas waktu tunggu balasan Muse habis.');
                        }
                    }, 650);
                }, 420);
            }, 180);
        }

        tungguSiap();
    };
})();
"#;
