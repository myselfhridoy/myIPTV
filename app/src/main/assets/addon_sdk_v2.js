/* ============================================================
   StreamBD Addon SDK v2
   Injected by the app before every addon script (VOD + Live).
   Provides the `sb` namespace + URL/URLSearchParams polyfills.
   Old addons keep working — every old global is untouched.
   ============================================================ */
(function (g) {
    function nat(name) {
        var f = g[name];
        return (typeof f === 'function') ? f : null;
    }
    function need(name) {
        var f = nat(name);
        if (!f) throw new Error('Addon SDK v2: native "' + name + '" is missing — update the app');
        return f;
    }
    function fmtArgs(args) {
        var out = [];
        for (var i = 0; i < args.length; i++) {
            var a = args[i];
            if (a !== null && typeof a === 'object') {
                try { out.push(JSON.stringify(a)); } catch (e) { out.push(String(a)); }
            } else {
                out.push(String(a));
            }
        }
        return out.join(' ');
    }

    /* ---------------- URLSearchParams polyfill ---------------- */
    if (typeof g.URLSearchParams === 'undefined') {
        function safeDecode(s) {
            try { return decodeURIComponent(String(s).replace(/\+/g, ' ')); }
            catch (e) { return String(s); }
        }
        function parseInto(pairs, init) {
            if (init === null || init === undefined) return;
            if (typeof init === 'string') {
                var s = init.charAt(0) === '?' ? init.slice(1) : init;
                if (!s) return;
                var parts = s.split('&');
                for (var i = 0; i < parts.length; i++) {
                    var part = parts[i];
                    if (!part) continue;
                    var idx = part.indexOf('=');
                    if (idx === -1) pairs.push([safeDecode(part), '']);
                    else pairs.push([safeDecode(part.slice(0, idx)), safeDecode(part.slice(idx + 1))]);
                }
                return;
            }
            if (Object.prototype.toString.call(init) === '[object Array]') {
                for (var j = 0; j < init.length; j++) {
                    var entry = init[j];
                    if (Object.prototype.toString.call(entry) === '[object Array]' && entry.length >= 1) {
                        pairs.push([String(entry[0]), String(entry.length > 1 ? entry[1] : '')]);
                    }
                }
                return;
            }
            if (typeof init.forEach === 'function' && typeof init.get === 'function') {
                init.forEach(function (v, k) { pairs.push([String(k), String(v)]); });
                return;
            }
            if (typeof init === 'object') {
                var keys = Object.keys(init);
                for (var k2 = 0; k2 < keys.length; k2++) pairs.push([keys[k2], String(init[keys[k2]])]);
            }
        }

        function URLSearchParams(init) {
            if (!(this instanceof URLSearchParams)) return new URLSearchParams(init);
            this._pairs = [];
            parseInto(this._pairs, init);
        }
        var USP = URLSearchParams.prototype;
        USP.append = function (k, v) { this._pairs.push([String(k), String(v)]); };
        USP.delete = function (k) {
            k = String(k);
            this._pairs = this._pairs.filter(function (p) { return p[0] !== k; });
        };
        USP.get = function (k) {
            k = String(k);
            for (var i = 0; i < this._pairs.length; i++) if (this._pairs[i][0] === k) return this._pairs[i][1];
            return null;
        };
        USP.getAll = function (k) {
            k = String(k);
            var out = [];
            for (var i = 0; i < this._pairs.length; i++) if (this._pairs[i][0] === k) out.push(this._pairs[i][1]);
            return out;
        };
        USP.has = function (k) {
            k = String(k);
            for (var i = 0; i < this._pairs.length; i++) if (this._pairs[i][0] === k) return true;
            return false;
        };
        USP.set = function (k, v) {
            k = String(k); v = String(v);
            var found = false;
            this._pairs = this._pairs.filter(function (p) {
                if (p[0] === k) { if (!found) { p[1] = v; found = true; return true; } return false; }
                return true;
            });
            if (!found) this._pairs.push([k, v]);
        };
        USP.sort = function () {
            this._pairs.sort(function (a, b) { return a[0] < b[0] ? -1 : (a[0] > b[0] ? 1 : 0); });
        };
        USP.forEach = function (cb, thisArg) {
            for (var i = 0; i < this._pairs.length; i++) cb.call(thisArg, this._pairs[i][1], this._pairs[i][0], this);
        };
        USP.keys = function () { return this._pairs.map(function (p) { return p[0]; }); };
        USP.values = function () { return this._pairs.map(function (p) { return p[1]; }); };
        USP.entries = function () { return this._pairs.map(function (p) { return [p[0], p[1]]; }); };
        USP.toString = function () {
            // spec: application/x-www-form-urlencoded — spaces as '+'
            return this._pairs.map(function (p) {
                return encodeURIComponent(p[0]).replace(/%20/g, '+') +
                    '=' + encodeURIComponent(p[1]).replace(/%20/g, '+');
            }).join('&');
        };
        Object.defineProperty(USP, 'size', { get: function () { return this._pairs.length; } });
        USP[Symbol.iterator] = function () { return this.entries()[Symbol.iterator](); };
        g.URLSearchParams = URLSearchParams;
    }

    /* ---------------- URL polyfill ---------------- */
    if (typeof g.URL === 'undefined') {
        function normalizePath(p) {
            var isAbs = p.charAt(0) === '/';
            var segs = p.split('/');
            var out = [];
            for (var i = 0; i < segs.length; i++) {
                var s = segs[i];
                if (s === '.') continue;
                if (s === '..') {
                    if (out.length > 0 && out[out.length - 1] !== '..') out.pop();
                    else if (!isAbs) out.push('..');
                    continue;
                }
                out.push(s);
            }
            var result = out.join('/');
            if (isAbs && result.charAt(0) !== '/') result = '/' + result;
            if (result === '') result = isAbs ? '/' : '.';
            return result;
        }
        function joinPath(dir, rel) {
            if (rel.charAt(0) === '/') return rel;
            var base = dir.slice(0, dir.lastIndexOf('/') + 1);
            return base + rel;
        }
        function parseAbsolute(url) {
            var m = /^([A-Za-z][A-Za-z0-9+.\-]*):\/\/([^/?#]*)([^?#]*)(\?[^#]*)?(#.*)?$/.exec(url);
            if (!m) return null;
            var authority = m[2];
            var host = '', port = '', username = '', password = '';
            var at = authority.lastIndexOf('@');
            if (at !== -1) {
                var auth = authority.slice(0, at);
                authority = authority.slice(at + 1);
                var cp = auth.indexOf(':');
                if (cp !== -1) { username = auth.slice(0, cp); password = auth.slice(cp + 1); }
                else username = auth;
            }
            if (authority.charAt(0) === '[') {
                var rb = authority.indexOf(']');
                if (rb !== -1) {
                    host = authority.slice(0, rb + 1);
                    var after = authority.slice(rb + 1);
                    if (after.charAt(0) === ':') port = after.slice(1);
                } else host = authority;
            } else {
                var c = authority.indexOf(':');
                if (c !== -1) { host = authority.slice(0, c); port = authority.slice(c + 1); }
                else host = authority;
            }
            return {
                protocol: m[1].toLowerCase() + ':',
                username: username, password: password,
                host: host.toLowerCase(), port: port,
                pathname: normalizePath(m[3] || '/'),
                search: m[4] || '',
                hash: m[5] || ''
            };
        }
        function parseRelative(url, baseParsed) {
            var protocol = baseParsed.protocol;
            var host = baseParsed.host, port = baseParsed.port;
            var username = baseParsed.username, password = baseParsed.password;
            var pathname, search = '', hash = '';
            if (url.slice(0, 2) === '//') {
                var m = /^\/\/([^/?#]*)([^?#]*)(\?[^#]*)?(#.*)?$/.exec(url);
                if (!m) return null;
                var authority = m[1];
                var c = authority.indexOf(':');
                if (c !== -1) { host = authority.slice(0, c).toLowerCase(); port = authority.slice(c + 1); }
                else host = authority.toLowerCase();
                pathname = m[2] || '/'; search = m[3] || ''; hash = m[4] || '';
                return { protocol: protocol, username: username, password: password, host: host, port: port, pathname: pathname, search: search, hash: hash };
            }
            if (url.charAt(0) === '/') {
                var m2 = /^\/([^?#]*)(\?[^#]*)?(#.*)?$/.exec(url);
                pathname = m2[1] ? '/' + m2[1] : '/';
                search = m2[2] || ''; hash = m2[3] || '';
                return { protocol: protocol, username: username, password: password, host: host, port: port, pathname: pathname, search: search, hash: hash };
            }
            if (url.charAt(0) === '#') {
                return { protocol: protocol, username: username, password: password, host: host, port: port, pathname: baseParsed.pathname, search: baseParsed.search, hash: url };
            }
            if (url === '') {
                return { protocol: protocol, username: username, password: password, host: host, port: port, pathname: baseParsed.pathname, search: baseParsed.search, hash: baseParsed.hash };
            }
            var m3 = /^([^?#]*)(\?[^#]*)?(#.*)?$/.exec(url);
            var relPath = m3[1] || '';
            search = m3[2] || ''; hash = m3[3] || '';
            var dir = baseParsed.pathname;
            var lastSlash = dir.lastIndexOf('/');
            var baseDir = lastSlash >= 0 ? dir.slice(0, lastSlash + 1) : '/';
            pathname = normalizePath(joinPath(baseDir, relPath));
            return { protocol: protocol, username: username, password: password, host: host, port: port, pathname: pathname, search: search, hash: hash };
        }
        function buildHref(p) {
            var hostPort = p.port ? (p.host + ':' + p.port) : p.host;
            var auth = '';
            if (p.username) auth = p.username + (p.password ? ':' + p.password : '') + '@';
            return p.protocol + '//' + auth + hostPort + p.pathname + p.search + p.hash;
        }
        function URL(input, base) {
            if (!(this instanceof URL)) return new URL(input, base);
            var url = String(input === null || input === undefined ? '' : input).trim();
            var parsed = parseAbsolute(url);
            if (!parsed) {
                if (base === null || base === undefined) throw new TypeError('Invalid URL: ' + url);
                var baseStr = String(base);
                var baseParsed = parseAbsolute(baseStr);
                if (!baseParsed) throw new TypeError('Invalid base URL: ' + baseStr);
                parsed = parseRelative(url, baseParsed);
                if (!parsed) throw new TypeError('Invalid URL: ' + url);
            }
            this._p = parsed;
            this.protocol = parsed.protocol;
            this.username = parsed.username;
            this.password = parsed.password;
            this.hostname = parsed.host;
            this.port = parsed.port;
            this.host = parsed.port ? (parsed.host + ':' + parsed.port) : parsed.host;
            this.pathname = parsed.pathname;
            this.search = parsed.search;
            this.hash = parsed.hash;
            this.origin = (this.protocol === 'file:' || this.protocol === 'data:') ? 'null' : (this.protocol + '//' + this.host);
            this.searchParams = new g.URLSearchParams(this.search);
            this.href = buildHref(parsed);
        }
        URL.prototype.toString = function () { return this.href; };
        URL.prototype.toJSON = function () { return this.href; };
        g.URL = URL;
    }

    /* ---------------- utf-8 <-> latin1 helpers (for base64) ---------------- */
    function utf8ToLatin1(str) {
        var enc = encodeURIComponent(str);
        var out = '';
        for (var i = 0; i < enc.length; i++) {
            var c = enc.charAt(i);
            if (c === '%') {
                out += String.fromCharCode(parseInt(enc.substr(i + 1, 2), 16));
                i += 2;
            } else out += c;
        }
        return out;
    }
    function latin1ToUtf8(str) {
        var pct = '';
        for (var i = 0; i < str.length; i++) {
            pct += '%' + ('0' + (str.charCodeAt(i) & 0xFF).toString(16)).slice(-2);
        }
        try { return decodeURIComponent(pct); } catch (e) { return str; }
    }

    /* ================= sb namespace ================= */
    var sb = {};
    sb.version = '2.0.0';
    sb.sdk = 2;
    sb.userAgent = 'Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36';

    /* ---- network ---- */
    sb.fetch = async function (url, options) {
        options = options || {};
        var nativeOpts = {
            method: options.method || 'GET',
            headers: options.headers || {},
            credentials: options.credentials || 'include',
            base64: !!options.base64
        };
        if (options.body !== null && options.body !== undefined) {
            nativeOpts.body = (typeof options.body === 'string') ? options.body : JSON.stringify(options.body);
        }
        if (options.timeoutMs) nativeOpts.timeoutMs = Number(options.timeoutMs);

        // v2 runtimes register __sbFetch; older v1 runtimes only have nativeFetchStr.
        // The native is ASYNC (bridge promise) — always await it.
        var fetchFn = nat('__sbFetch') || nat('nativeFetchStr');
        if (!fetchFn) throw new Error('Addon SDK v2: no fetch native available');
        var raw = await fetchFn(String(url), JSON.stringify(nativeOpts));
        var res;
        try { res = JSON.parse(raw); }
        catch (e) { throw new Error('sb.fetch: cannot parse native response'); }
        if (res.error || res.internal_error) throw new Error(res.error || res.internal_error);

        var headersObj = res.headers || {};
        var lower = {};
        Object.keys(headersObj).forEach(function (k) { lower[k.toLowerCase()] = headersObj[k]; });

        return {
            ok: !!res.ok,
            status: res.status,
            url: res.url || String(url),
            headers: {
                get: function (name) {
                    var v = lower[String(name).toLowerCase()];
                    return (v === undefined) ? null : v;
                },
                has: function (name) { return lower[String(name).toLowerCase()] !== undefined; }
            },
            _body: res.body || '',
            _base64: res.base64 || null,
            text: async function () { return this._body; },
            json: async function () { return JSON.parse(this._body || 'null'); },
            base64: async function () { return this._base64; }
        };
    };
    sb.text = async function (url, options) {
        var res = await sb.fetch(url, options);
        return await res.text();
    };
    sb.json = async function (url, options) {
        var res = await sb.fetch(url, options);
        return await res.json();
    };
    sb.fetchBase64 = async function (url, options) {
        var opts = {};
        if (options) for (var k in options) if (Object.prototype.hasOwnProperty.call(options, k)) opts[k] = options[k];
        opts.base64 = true;
        var res = await sb.fetch(url, opts);
        return { ok: res.ok, status: res.status, url: res.url, headers: res.headers, base64: res._base64 };
    };

    /* ---- timing ---- */
    sb.sleep = function (ms) {
        var n = Number(ms) || 0;
        if (n < 0) n = 0;
        if (n > 30000) n = 30000;
        if (n > 0) need('__sbSleep')(n);
        return Promise.resolve();
    };

    /* ---- logging / progress ---- */
    sb.log = function () { need('__sbLog')(fmtArgs([].slice.call(arguments))); };
    sb.info = sb.log;
    sb.warn = sb.log;
    sb.error = function () { need('__sbError')(fmtArgs([].slice.call(arguments))); };
    sb.progress = function (percent, message) {
        var f = nat('__sbProgress');
        if (f) f(Number(percent) || 0, String(message === undefined || message === null ? '' : message));
    };

    /* ---- persistent per-addon storage (survives app restarts) ---- */
    sb.storage = {
        get: function (key) {
            var v = need('__sbStorageGet')(String(key));
            return (v === null || v === undefined || v === '') ? null : v;
        },
        set: function (key, value) {
            need('__sbStorageSet')(String(key), (value === null || value === undefined) ? '' : String(value));
            return true;
        },
        remove: function (key) {
            need('__sbStorageRemove')(String(key));
            return true;
        },
        keys: function () {
            try { return JSON.parse(need('__sbStorageKeys')() || '[]'); }
            catch (e) { return []; }
        },
        all: function () {
            var ks = sb.storage.keys();
            var out = {};
            for (var i = 0; i < ks.length; i++) out[ks[i]] = sb.storage.get(ks[i]);
            return out;
        },
        clear: function () {
            var ks = sb.storage.keys();
            for (var i = 0; i < ks.length; i++) sb.storage.remove(ks[i]);
        }
    };

    /* ---- cookies ---- */
    sb.getCookies = function (url) {
        var f = nat('__sbGetCookies');
        return f ? f(String(url)) : '';
    };
    sb.setCookies = function (url, cookieStr) {
        var f = nat('__sbSetCookies');
        return f ? !!f(String(url), String(cookieStr)) : false;
    };

    /* ---- base64 ---- */
    sb.btoa = function (s) {
        var f = nat('__sbBtoa') || nat('nativeBtoa');
        return f ? f(String(s)) : '';
    };
    sb.atob = function (s) {
        var f = nat('__sbAtob') || nat('nativeAtob');
        return f ? f(String(s)) : '';
    };
    sb.base64 = {
        encode: function (str) { return sb.btoa(utf8ToLatin1(String(str))); },
        decode: function (b64) { return latin1ToUtf8(sb.atob(String(b64))); }
    };

    /* ---- url helpers ---- */
    sb.resolveUrl = function (base, rel) {
        rel = String(rel === null || rel === undefined ? '' : rel);
        base = String(base === null || base === undefined ? '' : base);
        if (/^[A-Za-z][A-Za-z0-9+.\-]*:/.test(rel)) return rel;
        if (!base) return rel;
        try { return new g.URL(rel, base).href; } catch (e) { return rel; }
    };
    sb.parseQueryString = function (qs) {
        var p = new g.URLSearchParams(String(qs === null || qs === undefined ? '' : qs));
        var out = {};
        p.forEach(function (v, k) { out[k] = v; });
        return out;
    };
    sb.buildQueryString = function (obj) {
        return new g.URLSearchParams(obj || {}).toString();
    };

    /* ---- misc helpers ---- */
    sb.randomInt = function (min, max) {
        return min + Math.floor(Math.random() * (max - min + 1));
    };
    sb.uuid = function () {
        return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
            var r = Math.random() * 16 | 0;
            var v = (c === 'x') ? r : ((r & 0x3) | 0x8);
            return v.toString(16);
        });
    };
    sb.chunk = function (arr, size) {
        var out = [];
        var n = Math.max(1, Number(size) || 1);
        for (var i = 0; i < arr.length; i += n) out.push(arr.slice(i, i + n));
        return out;
    };
    sb.mapLimit = async function (items, limit, fn) {
        var n = Math.max(1, Math.min(50, Number(limit) || 4));
        var results = new Array(items.length);
        var idx = 0;
        async function worker() {
            while (true) {
                var i = idx;
                idx++;
                if (i >= items.length) return;
                results[i] = await fn(items[i], i);
            }
        }
        var workers = [];
        var wCount = Math.min(n, items.length);
        for (var w = 0; w < wCount; w++) workers.push(worker());
        await Promise.all(workers);
        return results;
    };
    sb.tryRetry = async function (fn, opts) {
        opts = opts || {};
        var retries = (opts.retries !== undefined && opts.retries !== null) ? Number(opts.retries) : 2;
        var delay = (opts.delayMs !== undefined && opts.delayMs !== null) ? Number(opts.delayMs) : 500;
        var lastErr;
        for (var attempt = 0; attempt <= retries; attempt++) {
            try { return await fn(attempt); }
            catch (e) {
                lastErr = e;
                if (attempt < retries && delay > 0) await sb.sleep(delay * (attempt + 1));
            }
        }
        throw lastErr;
    };

    /* ---- incremental result emission (VOD addons) ----
       Push a partial sources array to the UI immediately, while the
       addon is still working. Dedup happens app-side.
       Example:  sb.emit([ {url: '...', quality: 'HD', provider: 'Me'} ]); */
    sb.emit = function (payload) {
        var f = nat('__sbEmit');
        if (!f) return false;
        var s = (typeof payload === 'string') ? payload : JSON.stringify(payload);
        f(s);
        return true;
    };

    /* ---- live playlist output helper ----
       channels: array of
         { name, logo, group, url,
           sources: { "SD": "url", "HD": "url" }  OR  [ {label,url}, ... ],
           headers: {...}, userAgent, referer, cookie,
           tokenUrl, tokenMatch, tokenReplace, tokenId }
       Returns a JSON string the app parses into channels
       (multi-source channels get the in-player source selector). */
    sb.live = function (channels) {
        var list = channels;
        if (list && !Array.isArray(list) && list.channels && Array.isArray(list.channels)) {
            list = list.channels;
        }
        if (!Array.isArray(list)) {
            throw new Error('sb.live: expected an array of channels');
        }
        var normalized = list.map(function (ch) {
            if (typeof ch === 'string') return { name: '', url: ch };
            var out = {};
            out.name = String(ch.name || ch.title || '');
            if (ch.logo) out.logo = String(ch.logo);
            out.group = String(ch.group || ch.category || ch['group-title'] || ch.groupTitle || '');
            var url = ch.url || ch.stream_url || ch.link || '';
            var sources = ch.sources;
            if (sources && !Array.isArray(sources) && typeof sources === 'object') {
                var smap = {};
                Object.keys(sources).forEach(function (k) {
                    var v = sources[k];
                    smap[String(k)] = (v && typeof v === 'object') ? String(v.url || '') : String(v);
                });
                if (Object.keys(smap).length) {
                    out.sources = smap;
                    if (!url) {
                        var firstKey = Object.keys(smap)[0];
                        url = smap[firstKey] || '';
                    }
                }
            } else if (Array.isArray(sources)) {
                var smap2 = {};
                sources.forEach(function (s, i) {
                    if (!s) return;
                    var label = String(s.label || s.name || ('Source ' + (i + 1)));
                    var su = String(s.url || '');
                    if (su) smap2[label] = su;
                });
                if (Object.keys(smap2).length) {
                    out.sources = smap2;
                    if (!url) {
                        var fk = Object.keys(smap2)[0];
                        url = smap2[fk] || '';
                    }
                }
            }
            if (url) out.url = String(url);
            if (ch.headers && typeof ch.headers === 'object') out.headers = ch.headers;
            if (ch.userAgent) out.userAgent = String(ch.userAgent);
            if (ch.referer) out.referer = String(ch.referer);
            if (ch.referrer) out.referer = String(ch.referrer);
            if (ch.cookie) out.cookie = String(ch.cookie);
            if (ch.tokenUrl) out.tokenUrl = String(ch.tokenUrl);
            if (ch.tokenMatch) out.tokenMatch = String(ch.tokenMatch);
            if (ch.tokenReplace) out.tokenReplace = String(ch.tokenReplace);
            if (ch.tokenId !== undefined && ch.tokenId !== null) out.tokenId = Number(ch.tokenId);
            return out;
        });
        return JSON.stringify({ version: 2, channels: normalized });
    };

    /* ---- catalog output helper (Movies-screen provider catalogs) ----
       items: array of
         { title, originalTitle?, year?, type? ("movie"|"tv"), section?, posterUrl? }
         — or plain strings (titles) —
         — or { rails: [ {title, items:[...] } ] } for multi-shelf providers
       App matches titles to TMDB; only matched items are shown. */
    sb.catalog = function (items) {
        var list = items;
        if (list && !Array.isArray(list) && Array.isArray(list.items)) list = list.items;
        // rails passthrough: { rails: [ {title, items:[...]} ] } — app-side parser
        // merges rail items into per-section shelves.
        if (list && !Array.isArray(list) && Array.isArray(list.rails)) {
            return JSON.stringify({ version: 2, rails: list.rails });
        }
        if (!Array.isArray(list)) {
            throw new Error('sb.catalog: expected an array of items');
        }
        var normalized = [];
        for (var i = 0; i < list.length; i++) {
            var it = list[i];
            if (typeof it === 'string') {
                if (it.trim()) normalized.push({ title: it.trim() });
                continue;
            }
            if (!it || typeof it !== 'object') continue;
            var title = String(it.title || it.name || it.displayName || '').trim();
            if (!title) continue;
            var out = { title: title };
            if (it.originalTitle || it.original_title) out.originalTitle = String(it.originalTitle || it.original_title);
            var y = Number(it.year || it.releaseYear || it.release_year || 0);
            if (y >= 1900 && y <= 2100) out.year = y;
            var t = String(it.type || it.mediaType || it.media_type || '').toLowerCase();
            if (t === 'tv' || t === 'show' || t === 'series') out.type = 'tv';
            else if (t === 'movie' || t === 'film') out.type = 'movie';
            if (it.section || it.rail) out.section = String(it.section || it.rail);
            if (it.posterUrl || it.poster || it.image) out.posterUrl = String(it.posterUrl || it.poster || it.image);
            normalized.push(out);
        }
        return JSON.stringify({ version: 2, items: normalized });
    };

    g.sb = sb;
})(typeof globalThis !== 'undefined' ? globalThis : this);