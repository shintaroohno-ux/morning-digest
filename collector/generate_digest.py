#!/usr/bin/env python3
"""
Morning Digest Collector
毎日朝6時に配信するニュース（5ジャンル各3〜5件）、note（3カテゴリ各1件）、
Googleトレンド（日本）を収集し、Gemini API で厳選・要約して JSON に書き出します。
"""

from __future__ import annotations

import datetime as dt
import html
import json
import os
import re
import sys
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from typing import Any, Dict, List, Optional

try:
    import feedparser  # type: ignore
except ImportError:
    feedparser = None

JST = dt.timezone(dt.timedelta(hours=9))

NEWS_FEEDS: Dict[str, Dict[str, Any]] = {
    "domestic": {
        "label": "国内",
        "urls": [
            "https://news.yahoo.co.jp/rss/topics/domestic.xml",
            "https://www3.nhk.or.jp/rss/news/cat0.xml",
            "https://news.google.com/rss/headlines/section/topic/NATION?hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "international": {
        "label": "国際",
        "urls": [
            "https://news.yahoo.co.jp/rss/topics/world.xml",
            "https://www3.nhk.or.jp/rss/news/cat6.xml",
            "https://news.google.com/rss/headlines/section/topic/WORLD?hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "sports": {
        "label": "スポーツ",
        "urls": [
            "https://news.yahoo.co.jp/rss/topics/sports.xml",
            "https://www3.nhk.or.jp/rss/news/cat7.xml",
            "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "economy": {
        "label": "経済",
        "urls": [
            "https://news.yahoo.co.jp/rss/topics/business.xml",
            "https://www3.nhk.or.jp/rss/news/cat5.xml",
            "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "ai": {
        "label": "AI",
        "urls": [
            "https://rss.itmedia.co.jp/rss/2.0/aiplus.xml",
            "https://news.yahoo.co.jp/rss/topics/it.xml",
            "https://news.google.com/rss/search?q=%E7%94%9F%E6%88%90AI+OR+AI+OR+%E4%BA%BA%E5%B7%A5%E7%9F%A5%E8%83%BD&hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "consulting": {
        "label": "コンサル業界",
        "urls": [
            "https://www.consul.global/feed/",
            "https://news.google.com/rss/search?q=%E3%82%B3%E3%83%B3%E3%82%B5%E3%83%AB%E3%83%86%E3%82%A3%E3%83%B3%E3%82%B0+OR+%E3%82%A2%E3%82%AF%E3%82%BB%E3%83%B3%E3%83%81%E3%83%A5%E3%82%A2+OR+%E3%83%9E%E3%83%83%E3%82%AD%E3%83%B3%E3%82%BC%E3%83%BC+OR+%E3%83%87%E3%83%AD%E3%82%A4%E3%83%88+OR+BCG+OR+PwC&hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
    "gadget": {
        "label": "ガジェット",
        "urls": [
            "https://rss.itmedia.co.jp/rss/2.0/mobile.xml",
            "https://rss.itmedia.co.jp/rss/2.0/pcuser.xml",
            "https://news.google.com/rss/search?q=%E3%82%AC%E3%82%B8%E3%82%A7%E3%83%83%E3%83%88+OR+%E3%82%B9%E3%83%9E%E3%83%9B+OR+iPhone+OR+Pixel&hl=ja&gl=JP&ceid=JP:ja",
        ],
    },
}

NOTE_FEEDS: Dict[str, Dict[str, Any]] = {
    "learning": {
        "label": "学び",
        "urls": [
            "https://note.com/hashtag/%E5%AD%A6%E3%81%B3/rss",
            "https://note.com/hashtag/%E5%8B%89%E5%BC%B7/rss",
        ],
    },
    "ai_usage": {
        "label": "AI活用",
        "urls": [
            "https://note.com/hashtag/AI%E6%B4%BB%E7%94%A8/rss",
            "https://note.com/hashtag/%E7%94%9F%E6%88%90AI/rss",
            "https://note.com/hashtag/AI/rss",
        ],
    },
    "gadget": {
        "label": "ガジェット",
        "urls": [
            "https://note.com/hashtag/%E3%82%AC%E3%82%B8%E3%82%A7%E3%83%83%E3%83%88/rss",
            "https://note.com/hashtag/%E3%82%AC%E3%82%B8%E3%82%A7%E3%83%83%E3%83%88%E7%B4%B9%E4%BB%8B/rss",
        ],
    },
    "popular": {
        "label": "今人気のある記事",
        "urls": [
            "https://note.com/recommend/rss",
            "https://note.com/hashtag/%E4%BB%8A%E6%97%A5%E3%81%AE%E6%B3%A8%E7%9B%AE%E8%A8%98%E4%BA%8B/rss",
        ],
    },
}

GOOGLE_TRENDS_RSS = "https://trends.google.co.jp/trending/rss?geo=JP"


def strip_html(text: str) -> str:
    if not text:
        return ""
    cleaned = re.sub(r"<[^>]+>", " ", text)
    cleaned = html.unescape(cleaned)
    cleaned = re.sub(r"\s+", " ", cleaned).strip()
    return cleaned


def fetch_url(url: str, timeout: int = 15) -> bytes:
    req = urllib.request.Request(
        url,
        headers={
            "User-Agent": "MorningDigestBot/1.0 (+https://github.com/)",
            "Accept": "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8",
        },
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def extract_og_image(url: str, timeout: int = 5) -> str:
    """記事ページ先頭から og:image / twitter:image を軽量に抽出します。"""
    if not url or "news.google.com/rss/articles/" in url:
        return ""
    try:
        req = urllib.request.Request(
            url,
            headers={
                "User-Agent": "Mozilla/5.0 (compatible; MorningDigestBot/1.0)",
                "Accept": "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8",
            },
        )
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            content_type = resp.headers.get("Content-Type", "")
            if "html" not in content_type.lower():
                return ""
            chunk = resp.read(65536).decode("utf-8", errors="ignore")
        patterns = [
            r'<meta[^>]+property=["\']og:image["\'][^>]+content=["\']([^"\']+)["\']',
            r'<meta[^>]+content=["\']([^"\']+)["\'][^>]+property=["\']og:image["\']',
            r'<meta[^>]+name=["\']twitter:image["\'][^>]+content=["\']([^"\']+)["\']',
            r'<meta[^>]+content=["\']([^"\']+)["\'][^>]+name=["\']twitter:image["\']',
        ]
        for pat in patterns:
            m = re.search(pat, chunk, re.IGNORECASE)
            if m:
                img = html.unescape(m.group(1)).strip()
                if img.startswith("http"):
                    return img
    except Exception:
        return ""
    return ""


def parse_rss_entries(url: str, max_items: int = 12) -> List[Dict[str, str]]:
    """RSS/Atom フィードを取得してエントリー一覧を返します。"""
    try:
        raw = fetch_url(url)
    except Exception as exc:
        print(f"[WARN] Failed to fetch {url}: {exc}", file=sys.stderr)
        return []

    if feedparser is not None:
        parsed = feedparser.parse(raw)
        entries: List[Dict[str, str]] = []
        for entry in parsed.entries[:max_items]:
            title = strip_html(getattr(entry, "title", ""))
            link = getattr(entry, "link", "")
            summary = strip_html(getattr(entry, "summary", "") or getattr(entry, "description", ""))
            published = getattr(entry, "published", "") or getattr(entry, "updated", "")
            source = ""
            if hasattr(entry, "source") and isinstance(entry.source, dict):
                source = entry.source.get("title", "")
            if not source and " - " in title:
                parts = title.rsplit(" - ", 1)
                if len(parts) == 2 and len(parts[1]) <= 30:
                    title, source = parts[0].strip(), parts[1].strip()
            author = getattr(entry, "author", "")
            traffic = getattr(entry, "ht_approx_traffic", "")
            image_url = ""
            if hasattr(entry, "media_thumbnail") and entry.media_thumbnail:
                image_url = entry.media_thumbnail[0].get("url", "")
            elif hasattr(entry, "media_content") and entry.media_content:
                image_url = entry.media_content[0].get("url", "")
            elif hasattr(entry, "enclosures") and entry.enclosures:
                for enc in entry.enclosures:
                    if str(enc.get("type", "")).startswith("image"):
                        image_url = enc.get("href", "") or enc.get("url", "")
                        break
            if not image_url:
                image_url = getattr(entry, "ht_picture", "") or ""
            news_item_url = getattr(entry, "ht_news_item_url", "")
            if news_item_url:
                link = news_item_url
            elif "trends.google" in link and "/rss" in link and title:
                link = f"https://www.google.com/search?q={urllib.parse.quote(title)}"
            if title and link:
                entries.append(
                    {
                        "title": title,
                        "url": link,
                        "summary": summary[:300],
                        "published": published,
                        "source": source or author,
                        "traffic": traffic,
                        "image_url": image_url,
                    }
                )
        return entries

    # 標準ライブラリによるフォールバックパーサー
    entries = []
    try:
        root = ET.fromstring(raw)
    except ET.ParseError as exc:
        print(f"[WARN] XML parse error for {url}: {exc}", file=sys.stderr)
        return []

    ns = {
        "ht": "https://trends.google.com/trending/rss",
        "media": "http://search.yahoo.com/mrss/",
    }
    items = root.findall(".//item")
    for item in items[:max_items]:
        title = strip_html(item.findtext("title") or "")
        link = (item.findtext("link") or "").strip()
        desc = strip_html(item.findtext("description") or "")
        pub_date = (item.findtext("pubDate") or "").strip()
        source_el = item.find("source")
        source = strip_html(source_el.text) if source_el is not None and source_el.text else ""
        if " - " in title:
            parts = title.rsplit(" - ", 1)
            if len(parts) == 2 and len(parts[1]) <= 30:
                title = parts[0].strip()
                if not source:
                    source = parts[1].strip()
        traffic_el = item.find("ht:approx_traffic", ns)
        traffic = (traffic_el.text or "").strip() if traffic_el is not None else ""
        image_url = ""
        thumb_el = item.find("media:thumbnail", ns)
        if thumb_el is not None:
            image_url = (thumb_el.attrib.get("url") or thumb_el.text or "").strip()
        if not image_url:
            pic_el = item.find("ht:picture", ns)
            if pic_el is not None and pic_el.text:
                image_url = pic_el.text.strip()
        if not image_url:
            enc_el = item.find("enclosure")
            if enc_el is not None and str(enc_el.attrib.get("type", "")).startswith("image"):
                image_url = (enc_el.attrib.get("url") or "").strip()
        news_url_el = item.find(".//ht:news_item_url", ns)
        if news_url_el is not None and news_url_el.text:
            link = news_url_el.text.strip()
        elif "trends.google" in link and "/rss" in link and title:
            link = f"https://www.google.com/search?q={urllib.parse.quote(title)}"
        if title and link:
            entries.append(
                {
                    "title": title,
                    "url": link,
                    "summary": desc[:300],
                    "published": pub_date,
                    "source": source,
                    "traffic": traffic,
                    "image_url": image_url,
                }
            )
    return entries


def collect_raw_data() -> Dict[str, Any]:
    news_raw: Dict[str, List[Dict[str, str]]] = {}
    for key, cfg in NEWS_FEEDS.items():
        collected: List[Dict[str, str]] = []
        seen_titles = set()
        for url in cfg["urls"]:
            for item in parse_rss_entries(url, max_items=10):
                norm = item["title"].lower()
                if norm not in seen_titles:
                    seen_titles.add(norm)
                    collected.append(item)
            if len(collected) >= 12:
                break
        news_raw[key] = collected[:12]

    notes_raw: Dict[str, List[Dict[str, str]]] = {}
    for key, cfg in NOTE_FEEDS.items():
        collected = []
        for url in cfg["urls"]:
            collected = parse_rss_entries(url, max_items=8)
            if collected:
                break
        notes_raw[key] = collected[:8]

    trends_raw = parse_rss_entries(GOOGLE_TRENDS_RSS, max_items=10)
    return {
        "news": news_raw,
        "notes": notes_raw,
        "trends": trends_raw,
    }


def build_fallback_digest(raw: Dict[str, Any], now_jst: dt.datetime) -> Dict[str, Any]:
    """GEMINI_API_KEY が未設定、または API エラー時のフォールバック生成"""
    news_sections = []
    for key, cfg in NEWS_FEEDS.items():
        items = []
        for entry in raw["news"].get(key, [])[:4]:
            summary = entry["summary"] or f"{entry['title']}に関する最新ニュースです。"
            items.append(
                {
                    "title": entry["title"],
                    "source": entry["source"] or "ニュース",
                    "summary": summary[:140],
                    "url": entry["url"],
                    "published_at": entry["published"],
                    "image_url": entry.get("image_url", ""),
                }
            )
        news_sections.append(
            {
                "id": key,
                "label": cfg["label"],
                "items": items,
            }
        )

    note_picks = []
    for key, cfg in NOTE_FEEDS.items():
        entries = raw["notes"].get(key, [])
        if entries:
            top = entries[0]
            note_picks.append(
                {
                    "category_id": key,
                    "category_label": cfg["label"],
                    "title": top["title"],
                    "author": top["source"] or "noteクリエイター",
                    "summary": (top["summary"] or f"note「{cfg['label']}」カテゴリの注目記事です。")[:140],
                    "url": top["url"],
                    "image_url": top.get("image_url", ""),
                }
            )

    trends = []
    for idx, entry in enumerate(raw["trends"][:8], start=1):
        trend_url = entry["url"]
        if not trend_url or ("trends.google" in trend_url and "/rss" in trend_url):
            trend_url = f"https://www.google.com/search?q={urllib.parse.quote(entry['title'])}"
        trends.append(
            {
                "rank": idx,
                "keyword": entry["title"],
                "traffic": entry["traffic"] or "急上昇",
                "description": (entry["summary"] or f"日本で注目されているトレンドワード「{entry['title']}」")[:100],
                "url": trend_url,
                "image_url": entry.get("image_url", ""),
            }
        )

    return {
        "date": now_jst.strftime("%Y-%m-%d"),
        "generated_at": now_jst.isoformat(),
        "briefing": f"{now_jst.strftime('%m月%d日')}の朝刊ダイジェストをお届けします。主要ニュース7ジャンル、noteおすすめ4記事、Googleトレンドをチェックしましょう。",
        "news_categories": news_sections,
        "note_picks": note_picks,
        "google_trends": trends,
    }


def curate_with_gemini(raw: Dict[str, Any], now_jst: dt.datetime) -> Optional[Dict[str, Any]]:
    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        print("[INFO] GEMINI_API_KEY is not set. Using RSS fallback.", file=sys.stderr)
        return None

    try:
        from google import genai
        from pydantic import BaseModel, Field
    except ImportError as exc:
        print(f"[WARN] google-genai or pydantic not installed: {exc}", file=sys.stderr)
        return None

    class NewsItem(BaseModel):
        title: str = Field(description="記事の簡潔でわかりやすい日本語タイトル")
        source: str = Field(description="配信元メディア名")
        summary: str = Field(description="2〜3行（80〜120文字程度）の日本語要約")
        url: str = Field(description="元記事のURL（入力データのURLをそのまま使用）")
        published_at: str = Field(default="", description="公開日時")

    class NewsCategory(BaseModel):
        id: str = Field(description="domestic, international, sports, economy, ai, consulting, gadget のいずれか")
        label: str = Field(description="国内, 国際, スポーツ, 経済, AI, コンサル業界, ガジェット のいずれか")
        items: List[NewsItem] = Field(description="3〜5件の厳選された主要ニュース")

    class NotePick(BaseModel):
        category_id: str = Field(description="learning, ai_usage, gadget, popular のいずれか")
        category_label: str = Field(description="学び, AI活用, ガジェット, 今人気のある記事 のいずれか")
        title: str = Field(description="note記事のタイトル")
        author: str = Field(description="著者名（不明なら 'noteクリエイター'）")
        summary: str = Field(description="おすすめ理由を含む80〜120文字程度の日本語要約")
        url: str = Field(description="元記事のURL（入力データのURLをそのまま使用）")

    class TrendItem(BaseModel):
        rank: int = Field(description="1からの順位")
        keyword: str = Field(description="トレンドキーワード")
        traffic: str = Field(description="検索ボリューム（例: 5万+、不明なら '急上昇'）")
        description: str = Field(description="なぜ話題になっているかの簡潔な一言解説（50文字以内）")
        url: str = Field(description="関連リンクURL")

    class DailyDigest(BaseModel):
        briefing: str = Field(description="今朝の全体ハイライトを2文以内でまとめた挨拶コメント")
        news_categories: List[NewsCategory] = Field(
            description="domestic(国内), international(国際), sports(スポーツ), economy(経済), ai(AI), consulting(コンサル業界), gadget(ガジェット) の順で全7カテゴリ"
        )
        note_picks: List[NotePick] = Field(
            description="learning(学び), ai_usage(AI活用), gadget(ガジェット), popular(今人気のある記事) の順で各1件ずつ計4件"
        )
        google_trends: List[TrendItem] = Field(description="Googleトレンドの上位5〜8件")

    prompt = f"""あなたは毎朝6時に配信するパーソナルニュースアプリの優秀な編集長です。
以下の収集データ（本日 {now_jst.strftime('%Y年%m月%d日')}）から、読者にとって価値の高い情報を厳選し、わかりやすい日本語で要約してください。

## 厳守ルール
1. **URLは必ず入力データに含まれるものを一字一句変えずにそのまま使うこと（捏造禁止）**。
2. ニュースは以下の7ジャンルすべてを含め、各ジャンル **3〜5件** 厳選すること:
   - `domestic`（国内）
   - `international`（国際）
   - `sports`（スポーツ）
   - `economy`（経済）
   - `ai`（AI）
   - `consulting`（コンサル業界）
   - `gadget`（ガジェット）
3. note は以下の4カテゴリから **各1件ずつ（計4件）** ピックアップすること:
   - `learning`（学び）
   - `ai_usage`（AI活用）
   - `gadget`（ガジェット）
   - `popular`（今人気のある記事）
4. Googleトレンドは上位5〜8件を、忙しい朝でもすぐ理解できる一言解説つきでまとめること。
5. 入力が空のカテゴリがある場合は、空リストで返してよい（架空の記事を作らないこと）。

## 収集データ (JSON)
{json.dumps(raw, ensure_ascii=False)}
"""

    try:
        client = genai.Client(api_key=api_key)
        interaction = client.interactions.create(
            model="gemini-helium",
            input=prompt,
            response_format={
                "type": "text",
                "mime_type": "application/json",
                "schema": DailyDigest.model_json_schema(),
            },
        )
        parsed = DailyDigest.model_validate_json(interaction.output_text)
        result = parsed.model_dump()
        return {
            "date": now_jst.strftime("%Y-%m-%d"),
            "generated_at": now_jst.isoformat(),
            **result,
        }
    except Exception as exc:
        print(f"[WARN] Gemini curation failed, falling back to RSS: {exc}", file=sys.stderr)
        return None


def enrich_missing_images(digest: Dict[str, Any], raw: Dict[str, Any]) -> Dict[str, Any]:
    """RSSに既にある画像URLをマッピングし、不足分はOGP画像を並列取得して補完します。"""
    url_to_img: Dict[str, str] = {}
    for entries in raw.get("news", {}).values():
        for e in entries:
            if e.get("url") and e.get("image_url"):
                url_to_img[e["url"]] = e["image_url"]
    for entries in raw.get("notes", {}).values():
        for e in entries:
            if e.get("url") and e.get("image_url"):
                url_to_img[e["url"]] = e["image_url"]
    for e in raw.get("trends", []):
        if e.get("url") and e.get("image_url"):
            url_to_img[e["url"]] = e["image_url"]

    targets: List[Dict[str, Any]] = []
    for cat in digest.get("news_categories", []):
        for item in cat.get("items", []):
            if not item.get("image_url") and item.get("url") in url_to_img:
                item["image_url"] = url_to_img[item["url"]]
            if not item.get("image_url"):
                targets.append(item)
    for pick in digest.get("note_picks", []):
        if not pick.get("image_url") and pick.get("url") in url_to_img:
            pick["image_url"] = url_to_img[pick["url"]]
        if not pick.get("image_url"):
            targets.append(pick)
    for trend in digest.get("google_trends", []):
        if not trend.get("image_url") and trend.get("url") in url_to_img:
            trend["image_url"] = url_to_img[trend["url"]]
        if not trend.get("image_url"):
            targets.append(trend)

    if targets:
        with ThreadPoolExecutor(max_workers=8) as pool:
            fetched = list(pool.map(lambda it: extract_og_image(it.get("url", "")), targets))
        for item, img in zip(targets, fetched):
            if img:
                item["image_url"] = img

    return digest


def main() -> int:
    now_jst = dt.datetime.now(JST)
    repo_root = Path(__file__).resolve().parent.parent
    out_path = Path(os.environ.get("OUTPUT_PATH", repo_root / "docs" / "daily_digest.json"))
    out_path.parent.mkdir(parents=True, exist_ok=True)

    print(f"[INFO] Collecting feeds at {now_jst.isoformat()}...")
    raw = collect_raw_data()

    digest = curate_with_gemini(raw, now_jst)
    if digest is None:
        digest = build_fallback_digest(raw, now_jst)

    digest = enrich_missing_images(digest, raw)

    out_path.write_text(json.dumps(digest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"[INFO] Wrote digest to {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
