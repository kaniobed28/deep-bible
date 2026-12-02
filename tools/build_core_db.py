"""
Builds core.db: the database bundled inside the app.

Contents
  * KJV (eBible.org "eng-kjv2006", public domain) with Strong's numbers per word
  * Strong's Greek + Hebrew lexicons (OpenScriptures, CC-BY-SA)

Usage:  python tools/build_core_db.py
Output: shared/src/commonMain/composeResources/files/core.db

The table layout MUST match shared/src/commonMain/sqldelight/com/deepbible/db/Bible.sq
"""
import io
import json
import re
import sqlite3
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
OUT = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "files" / "core.db"

KJV_URL = "https://ebible.org/Scriptures/eng-kjv2006_usfm.zip"
GREEK_URL = "https://raw.githubusercontent.com/openscriptures/strongs/master/greek/strongs-greek-dictionary.js"
HEBREW_URL = "https://raw.githubusercontent.com/openscriptures/strongs/master/hebrew/strongs-hebrew-dictionary.js"

SCHEMA_VERSION = 2  # SQLDelight schema version (PRAGMA user_version)

BOOKS = [
    ("GEN", "Genesis"), ("EXO", "Exodus"), ("LEV", "Leviticus"), ("NUM", "Numbers"),
    ("DEU", "Deuteronomy"), ("JOS", "Joshua"), ("JDG", "Judges"), ("RUT", "Ruth"),
    ("1SA", "1 Samuel"), ("2SA", "2 Samuel"), ("1KI", "1 Kings"), ("2KI", "2 Kings"),
    ("1CH", "1 Chronicles"), ("2CH", "2 Chronicles"), ("EZR", "Ezra"), ("NEH", "Nehemiah"),
    ("EST", "Esther"), ("JOB", "Job"), ("PSA", "Psalms"), ("PRO", "Proverbs"),
    ("ECC", "Ecclesiastes"), ("SNG", "Song of Solomon"), ("ISA", "Isaiah"), ("JER", "Jeremiah"),
    ("LAM", "Lamentations"), ("EZK", "Ezekiel"), ("DAN", "Daniel"), ("HOS", "Hosea"),
    ("JOL", "Joel"), ("AMO", "Amos"), ("OBA", "Obadiah"), ("JON", "Jonah"),
    ("MIC", "Micah"), ("NAM", "Nahum"), ("HAB", "Habakkuk"), ("ZEP", "Zephaniah"),
    ("HAG", "Haggai"), ("ZEC", "Zechariah"), ("MAL", "Malachi"),
    ("MAT", "Matthew"), ("MRK", "Mark"), ("LUK", "Luke"), ("JHN", "John"),
    ("ACT", "Acts"), ("ROM", "Romans"), ("1CO", "1 Corinthians"), ("2CO", "2 Corinthians"),
    ("GAL", "Galatians"), ("EPH", "Ephesians"), ("PHP", "Philippians"), ("COL", "Colossians"),
    ("1TH", "1 Thessalonians"), ("2TH", "2 Thessalonians"), ("1TI", "1 Timothy"),
    ("2TI", "2 Timothy"), ("TIT", "Titus"), ("PHM", "Philemon"), ("HEB", "Hebrews"),
    ("JAS", "James"), ("1PE", "1 Peter"), ("2PE", "2 Peter"), ("1JN", "1 John"),
    ("2JN", "2 John"), ("3JN", "3 John"), ("JUD", "Jude"), ("REV", "Revelation"),
]

DDL = """
CREATE TABLE translation (
  id TEXT NOT NULL PRIMARY KEY,
  name TEXT NOT NULL,
  short_name TEXT NOT NULL,
  language TEXT NOT NULL,
  direction TEXT NOT NULL DEFAULT 'ltr',
  has_strongs INTEGER NOT NULL DEFAULT 0,
  license TEXT
);
CREATE TABLE book (
  translation_id TEXT NOT NULL,
  book_id TEXT NOT NULL,
  ord INTEGER NOT NULL,
  name TEXT NOT NULL,
  chapters INTEGER NOT NULL,
  PRIMARY KEY (translation_id, book_id)
);
CREATE TABLE verse (
  translation_id TEXT NOT NULL,
  book_id TEXT NOT NULL,
  chapter INTEGER NOT NULL,
  verse INTEGER NOT NULL,
  text TEXT NOT NULL,
  tagged TEXT,
  PRIMARY KEY (translation_id, book_id, chapter, verse)
);
CREATE TABLE lexicon (
  strong TEXT NOT NULL PRIMARY KEY,
  lemma TEXT NOT NULL,
  translit TEXT,
  pronunciation TEXT,
  derivation TEXT,
  definition TEXT,
  kjv_usage TEXT
);
CREATE TABLE setting (
  key TEXT NOT NULL PRIMARY KEY,
  value TEXT NOT NULL
);
CREATE TABLE mark (
  book_id TEXT NOT NULL,
  chapter INTEGER NOT NULL,
  verse INTEGER NOT NULL,
  highlight INTEGER,
  bookmarked INTEGER NOT NULL DEFAULT 0,
  created INTEGER NOT NULL,
  PRIMARY KEY (book_id, chapter, verse)
);
"""


def fetch(url: str, name: str) -> bytes:
    CACHE.mkdir(parents=True, exist_ok=True)
    f = CACHE / name
    if not f.exists():
        print("downloading", url)
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "deep-bible-builder"})
            f.write_bytes(urllib.request.urlopen(req, timeout=120).read())
        except urllib.error.URLError as e:
            # Python's CA bundle can be out of date on some machines; curl uses the OS store.
            print("  urllib failed (", e.reason, ") - retrying with curl")
            subprocess.run(["curl", "-fsSL", "-o", str(f), url], check=True)
    return f.read_bytes()


def norm_strong(s: str) -> str | None:
    m = re.match(r"^([GH])0*(\d+)([a-z]?)$", s.strip())
    return f"{m.group(1)}{m.group(2)}{m.group(3)}" if m else None


# ---------- USFM ----------
WORD_RE = re.compile(r"\\\+?w\s+([^|\\]*?)\|([^\\]*?)\\\+?w\*")
NOTE_RE = re.compile(r"\\(f|x|fe)\s.*?\\\1\*", re.S)
MARKER_RE = re.compile(r"\\\+?[a-z]+\d*\*?")


def clean_spaces(s: str) -> str:
    s = re.sub(r"\s+", " ", s).strip()
    return re.sub(r"\s+([,.;:!?)])", r"\1", s)


def usfm_verse(raw: str) -> tuple[str, str, int]:
    """Return (plain text, tagged text, tagged word count).
    Tagged words are written as {word|H430}; multiple numbers joined by '+'."""
    raw = NOTE_RE.sub("", raw).replace("¶", " ")
    tagged_count = 0

    def tag(m):
        nonlocal tagged_count
        word, attrs = m.group(1), m.group(2)
        sm = re.search(r'strong="([^"]+)"', attrs)
        nums = [norm_strong(x) for x in sm.group(1).split(",")] if sm else []
        nums = [n for n in nums if n]
        if not nums:
            return word
        tagged_count += 1
        return "{" + word + "|" + "+".join(nums) + "}"

    tagged = WORD_RE.sub(tag, raw)
    tagged = clean_spaces(MARKER_RE.sub(" ", tagged))
    # \add ... \add* leaves extra spaces, handled by clean_spaces
    plain = re.sub(r"\{([^|}]*)\|[^}]*\}", r"\1", tagged)
    return plain, tagged, tagged_count


def parse_usfm_book(text: str):
    chapter = 0
    verses = {}  # (ch, v) -> raw
    cur = None
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        m = re.match(r"^\\c\s+(\d+)", line)
        if m:
            chapter = int(m.group(1))
            cur = None
            continue
        if re.match(r"^\\(id|ide|h|toc\d|mt\d?|ms\d?|s\d?|r|d|rem|sts|cl)\b", line):
            # headings / metadata ("\d" is the psalm title: keep it out of verse text)
            continue
        # a line may hold several verses
        parts = re.split(r"\\v\s+(\d+[a-z]?)\s", line)
        if parts[0].strip() and cur is not None:
            verses[cur] += " " + parts[0]
        for i in range(1, len(parts), 2):
            vnum = int(re.match(r"\d+", parts[i]).group(0))
            cur = (chapter, vnum)
            verses[cur] = verses.get(cur, "") + " " + parts[i + 1]
    return verses


# ---------- Strong's ----------
def load_js_dict(raw: bytes) -> dict:
    s = raw.decode("utf-8")
    start = s.index("{", s.index("= "))
    end = s.rindex("}") + 1
    return json.loads(s[start:end])


def main():
    if OUT.exists():
        OUT.unlink()
    OUT.parent.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(OUT)
    db.executescript(DDL)

    # Lexicon
    count = 0
    for url, name in ((GREEK_URL, "greek.js"), (HEBREW_URL, "hebrew.js")):
        d = load_js_dict(fetch(url, name))
        for key, e in d.items():
            k = norm_strong(key)
            if not k:
                continue
            db.execute(
                "INSERT OR REPLACE INTO lexicon VALUES (?,?,?,?,?,?,?)",
                (
                    k,
                    (e.get("lemma") or "").strip(),
                    (e.get("translit") or e.get("xlit") or "").strip() or None,
                    (e.get("pron") or "").strip() or None,
                    (e.get("derivation") or "").strip() or None,
                    (e.get("strongs_def") or "").strip() or None,
                    (e.get("kjv_def") or "").strip() or None,
                ),
            )
            count += 1
    print("lexicon entries:", count)

    # KJV
    z = zipfile.ZipFile(io.BytesIO(fetch(KJV_URL, "kjv_usfm.zip")))
    files = {}
    for n in z.namelist():
        m = re.match(r"^\d+-([1-3A-Z]{3})eng-kjv2006\.usfm$", n)
        if m:
            files[m.group(1)] = n

    db.execute(
        "INSERT INTO translation VALUES (?,?,?,?,?,?,?)",
        ("KJV", "King James Version (with Strong's)", "KJV", "eng", "ltr", 1, "Public Domain"),
    )
    total_verses = total_tagged = 0
    for order, (code, name) in enumerate(BOOKS, start=1):
        if code not in files:
            sys.exit(f"missing book {code} in KJV zip")
        verses = parse_usfm_book(z.read(files[code]).decode("utf-8-sig"))
        chapters = max(c for c, _ in verses)
        db.execute("INSERT INTO book VALUES (?,?,?,?,?)", ("KJV", code, order, name, chapters))
        for (c, v), raw in sorted(verses.items()):
            plain, tagged, n = usfm_verse(raw)
            total_tagged += n
            total_verses += 1
            db.execute(
                "INSERT INTO verse VALUES (?,?,?,?,?,?)",
                ("KJV", code, c, v, plain, tagged if n else None),
            )
    print("KJV verses:", total_verses, "tagged words:", total_tagged)

    db.execute("INSERT INTO setting VALUES ('core_version', '2')")
    db.commit()
    db.execute(f"PRAGMA user_version = {SCHEMA_VERSION}")
    db.execute("VACUUM")
    db.close()
    print("wrote", OUT, f"{OUT.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
