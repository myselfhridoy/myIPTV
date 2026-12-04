// ─────────────────────────────────────────────────────────────
// Example CATALOG addon (Movies screen-এ provider shelf)
// ─────────────────────────────────────────────────────────────
// এই addon টি একটি fictional provider থেকে title list নিয়ে আসে।
// App প্রতিটি title-কে TMDB-তে search করে match করবে; ক্লিক করলে
// আগের মতোই আপনার নিজের VOD addon থেকে source আসবে।
//
// Contract:
//   • generateCatalog(ctx) function থাকা লাগবে (বা module.exports = fn)
//   • return: sb.catalog([...]) অথবা raw array / JSON string
//   • ctx = { sdk: 2 }
//
// Item shape (sb.catalog normalize করে):
//   { title, originalTitle?, year?, type? ("movie"|"tv"), section?, posterUrl? }
//   অথবা শুধু string title
// ─────────────────────────────────────────────────────────────

async function generateCatalog(ctx) {
    // উদাহরণ: সরাসরি একটা static JSON endpoint (আপনার নিজের server/worker)
    // বাস্তব provider-এর ক্ষেত্রে sb.fetch() দিয়ে HTML/API name parse করবেন।
    var url = "https://example.com/provider-catalog.json";

    var items;
    try {
        var resp = await sb.fetch(url, { timeoutMs: 15000 });
        if (!resp.ok) throw new Error("HTTP " + resp.status);
        var data = await resp.json();
        // expected: { items: [ {title, year?, type?}, ... ] } বা সরাসরি array
        items = Array.isArray(data) ? data : (data.items || data.results || []);
    } catch (e) {
        // Net fail করলে placeholder list — UI খালি থাকবে না
        sb.log("catalog fetch failed: " + e.message);
        items = [];
    }

    // normalize + optional section যোগ
    var out = items.map(function (it) {
        if (typeof it === "string") return { title: it, section: "Example Catalog" };
        return {
            title: it.title || it.name || "",
            year: it.year || undefined,
            type: (it.type === "series" || it.type === "show") ? "tv" : (it.type || undefined),
            section: it.section || "Example Catalog"
        };
    }).filter(function (it) { return it.title && it.title.trim(); });

    return sb.catalog(out);
}

// Node/module-style consumers-এর জন্য
if (typeof module !== "undefined" && module.exports) {
    module.exports = { generateCatalog: generateCatalog };
}