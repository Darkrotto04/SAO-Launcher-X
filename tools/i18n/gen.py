#!/usr/bin/env python3
"""Generate ui/i18n/I18n.kt dictionary from tools/i18n/*.tsv.

TSV format: <Indonesian source>\t<English>
  - plain line        -> exact match
  - contains {0},{1}  -> pattern (placeholders translated recursively)
  - starts with ^     -> prefix match
Keys are written as Kotlin string literals (keep \" and \n escapes).
Run from anywhere:  python3 tools/i18n/gen.py
"""
import os
HERE=os.path.dirname(os.path.abspath(__file__))
ROOT=os.path.dirname(os.path.dirname(HERE))
import glob,re
exact={};pat={};pre={}
for f in sorted(glob.glob(os.path.join(HERE,'*.tsv'))):
    for line in open(f,encoding='utf-8'):
        line=line.rstrip('\n')
        if not line: continue
        k,v=line.split('\t')
        if k.startswith('^'): pre[k[1:]]=v
        elif re.search(r'\{\d\}',k): pat[k]=v
        elif k!=v: exact[k]=v
def kl(s): return s.replace('$','\\$')
def chunks(d,name,fn):
    it=list(d.items());o=[]
    cs=[it[i:i+150] for i in range(0,len(it),150)]
    for i,c in enumerate(cs):
        o.append(f'\n    private fun {name}{i}(m: {fn}) {{\n')
        for k,v in c: o.append(f'        m["{kl(k)}"] = "{kl(v)}"\n')
        o.append('    }\n')
    return o,len(cs)
eo,en=chunks(exact,'en','HashMap<String, String>')
po,pn=chunks(pat,'pat','LinkedHashMap<String, String>')
ro,rn=chunks(pre,'pre','LinkedHashMap<String, String>')
src=open(os.path.join(ROOT,'app/src/main/java/com/aincrad/launcher/ui/i18n/I18n.kt'),encoding='utf-8').read()
head=src[:src.index('    val isEn') if '    val isEn' in src else src.index('    /** Terjemahkan teks UI.')]
tail=src[src.index('/** Pengganti material3 Text'):]
body='''    val isEn: Boolean get() = lang == AppLang.EN

    /** Pilih teks sesuai bahasa aktif, untuk teks yang disusun di kode. */
    fun pick(id: String, en: String): String = if (lang == AppLang.EN) en else id

    private val cache = HashMap<String, String>()

    /** Terjemahkan teks UI. Bila tidak ada di kamus, teks asli dikembalikan. */
    fun tr(text: String): String {
        if (lang == AppLang.ID || text.isEmpty()) return text
        if (text.none { it.isLetter() }) return text
        synchronized(cache) { cache[text]?.let { return it } }
        val out = translate(text, 0)
        synchronized(cache) {
            if (cache.size > 3000) cache.clear()
            cache[text] = out
        }
        return out
    }

    private fun translate(text: String, depth: Int): String {
        EN[text]?.let { return it }
        if (text.any { it.isLetter() } && text == text.uppercase()) EN_UPPER[text]?.let { return it }
        if (depth > 3) return text
        for (p in PATTERNS) {
            if (p.anchor.isNotEmpty() && !text.contains(p.anchor)) continue
            val m = p.regex.matchEntire(text) ?: continue
            var out = p.en
            m.groupValues.drop(1).forEachIndexed { i, g ->
                out = out.replace("{$i}", if (g.isBlank()) g else translate(g, depth + 1))
            }
            return out
        }
        for ((src, dst) in PREFIX) {
            if (text.startsWith(src)) return dst + translate(text.substring(src.length), depth + 1)
        }
        // Kalimat gabungan "A · B" atau baris-baris: terjemahkan per bagian.
        for (sep in SEPARATORS) {
            if (text.contains(sep)) {
                val parts = text.split(sep)
                val tr = parts.map { translate(it, depth + 1) }
                if (tr != parts) return tr.joinToString(sep)
            }
        }
        return text
    }

    private val SEPARATORS = listOf("\\n", " · ", " — ")

    private class Pattern(val regex: Regex, val en: String, val anchor: String)

    private val EN: Map<String, String> by lazy {
        HashMap<String, String>(2400).apply {
''' + ''.join(f'            en{i}(this)\n' for i in range(en)) + '''        }
    }

    private val EN_UPPER: Map<String, String> by lazy {
        HashMap<String, String>(2400).apply { EN.forEach { (k, v) -> put(k.uppercase(), v.uppercase()) } }
    }

    private val PATTERNS: List<Pattern> by lazy {
        val raw = LinkedHashMap<String, String>()
''' + ''.join(f'        pat{i}(raw)\n' for i in range(pn)) + '''        raw.entries.map { (k, v) ->
            val pieces = k.split(Regex("\\\\{\\\\d+\\\\}"))
            val sb = StringBuilder()
            pieces.forEachIndexed { i, s ->
                sb.append(Regex.escape(s))
                if (i < pieces.size - 1) sb.append("(.*?)")
            }
            // Urutan {n} di sumber selalu 0,1,2… sehingga grup regex = indeks.
            Pattern(Regex(sb.toString(), RegexOption.DOT_MATCHES_ALL), v, pieces.maxByOrNull { it.length } ?: "")
        }.sortedByDescending { it.anchor.length }
    }

    /** Awalan teks dinamis, mis. "Update gagal: <pesan>". */
    private val PREFIX: List<Pair<String, String>> by lazy {
        val raw = LinkedHashMap<String, String>()
''' + ''.join(f'        pre{i}(raw)\n' for i in range(rn)) + '''        (raw.entries.map { it.key to it.value } +
            EN.entries.filter { it.key.endsWith(": ") }.map { it.key to it.value })
            .sortedByDescending { it.first.length }
    }
''' + ''.join(eo+po+ro) + '}\n\n'
tail=tail if 'fun ln(' in tail else tail.replace('fun tr(text: String): String = L.tr(text)','fun tr(text: String): String = L.tr(text)\n\nfun tr(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.AnnotatedString = text\n\n/** Teks dua bahasa langsung di kode. */\nfun ln(id: String, en: String): String = L.pick(id, en)')
open(os.path.join(ROOT,'app/src/main/java/com/aincrad/launcher/ui/i18n/I18n.kt'),'w',encoding='utf-8').write(head+body+tail)
print(len(exact),len(pat),len(pre))
