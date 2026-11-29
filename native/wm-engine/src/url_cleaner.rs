//! Zero-regex tracking-parameter stripper and URL cleaner
//! (`wm-engine::url_cleaner`).
//!
//! Removes analytics, referral, and click-ID parameters (UTM, Facebook, Google,
//! TikTok, Amazon, YouTube, X/Twitter, Instagram, Spotify, AliExpress, etc.)
//! while preserving functional parameters (`v`, `t`, `q`, `id`, `list`, `page`).

use crate::clip_entities::trim_url_tail;

const GLOBAL_STRIP_PREFIXES: &[&str] = &[
    "utm_", "mtm_", "pk_", "hsa_", "ga_", "mc_", "oly_", "vero_",
    "wicked", "mkt_", "stm_", "itm_", "ns_", "pf_rd_", "pd_rd_", "ref_", "aff_",
];

const GLOBAL_STRIP_EXACT: &[&str] = &[
    "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid",
    "twclid", "ttclid", "yclid", "li_fat_id", "igshid", "igsh", "si",
    "s_cid", "icid", "spm", "scm", "ref_src", "ref_url", "referrer",
    "feature", "pp", "ab_channel", "trk", "trkinfo", "lipi", "midtoken",
    "mide", "otc", "refid", "_ga", "_gl", "_hsenc", "_hsmi", "_openstat",
    "hsctatracking", "rb_clickid", "s_kwcid", "epik", "irclickid", "irgwc",
    "zanpid", "awc", "wt_mc", "wt_zmc", "ncid", "sr_share", "share_id",
    "rdt_cid", "share_app_id", "is_from_webapp", "sender_device",
    "sender_web_id", "mibextid", "sfnsn", "rdid", "share_url", "dlsi", "sp_cid",
];

fn extract_host_lower(before_query: &str) -> String {
    let after_scheme = if let Some(idx) = before_query.find("://") {
        &before_query[idx + 3..]
    } else {
        before_query
    };
    let authority = after_scheme.split('/').next().unwrap_or(after_scheme);
    let host_port = authority.rsplit('@').next().unwrap_or(authority);
    let host = host_port.split(':').next().unwrap_or(host_port).to_lowercase();
    host.strip_prefix("www.").unwrap_or(&host).to_owned()
}

fn is_amazon_host(host: &str) -> bool {
    host.starts_with("amazon.")
        || host.contains(".amazon.")
        || host == "amzn.to"
        || host == "amzn.eu"
        || host == "amzn.asia"
}

fn is_youtube_host(host: &str) -> bool {
    host == "youtube.com" || host == "m.youtube.com" || host == "youtu.be" || host == "music.youtube.com"
}

fn is_twitter_host(host: &str) -> bool {
    host == "twitter.com" || host == "mobile.twitter.com" || host == "x.com" || host == "mobile.x.com"
}

fn is_aliexpress_host(host: &str) -> bool {
    host.contains("aliexpress.") || host.contains("alibaba.") || host.contains("temu.com") || host.contains("shopee.")
}

fn should_strip_param(key_lower: &str, host: &str, extra_strip: &[String]) -> bool {
    if key_lower.is_empty() {
        return false;
    }
    if is_youtube_host(host) && matches!(key_lower, "v" | "t" | "list" | "index" | "start" | "end" | "search_query") {
        return false;
    }
    for &pref in GLOBAL_STRIP_PREFIXES {
        if key_lower.starts_with(pref) {
            return true;
        }
    }
    if GLOBAL_STRIP_EXACT.contains(&key_lower) {
        return true;
    }
    if is_amazon_host(host)
        && matches!(
            key_lower,
            "ref" | "qid" | "sr" | "keywords" | "dib" | "dib_tag" | "sprefix"
                | "crid" | "psc" | "th" | "tag" | "linkcode" | "camp"
                | "creative" | "ascsubtag" | "content-id"
        )
    {
        return true;
    }
    if is_twitter_host(host) && matches!(key_lower, "s" | "t" | "cxt") {
        return true;
    }
    if is_youtube_host(host) && matches!(key_lower, "kw" | "app") {
        return true;
    }
    if (host == "reddit.com" || host.ends_with(".reddit.com"))
        && matches!(key_lower, "rdt" | "chainedposts" | "share_id")
    {
        return true;
    }
    if is_aliexpress_host(host)
        && matches!(
            key_lower,
            "algo_pvid" | "algo_exp_id" | "pdp_npi" | "curpageloguid"
                | "utparam-url" | "gatewayadapt" | "sk" | "terminal_id"
                | "_x_sessn_id" | "refer_page_name" | "refer_page_id" | "refer_page_sn"
        )
    {
        return true;
    }
    if (host == "open.spotify.com" || host == "spotify.com") && matches!(key_lower, "nd" | "context") {
        return true;
    }
    if host.contains("medium.com") || host.contains("substack.com") {
        if matches!(key_lower, "source" | "sk" | "gi" | "triedredirect" | "r") {
            return true;
        }
    }
    for custom in extra_strip {
        let c = custom.trim().to_lowercase();
        if !c.is_empty() && key_lower == c {
            return true;
        }
    }
    false
}

fn strip_amazon_ref_path(base: &str) -> &str {
    if let Some(scheme_pos) = base.find("://") {
        let path_start = match base[scheme_pos + 3..].find('/') {
            Some(rel) => scheme_pos + 3 + rel,
            None => return base,
        };
        let path = &base[path_start..];
        if let Some(ref_pos) = path.find("/ref=") {
            return &base[..path_start + ref_pos];
        }
    }
    base
}

/// Cleans tracking parameters and Amazon `/ref=...` tails from a single URL.
pub fn clean_url(raw: &str, extra_strip: &[String]) -> String {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    let (before_frag, frag_opt) = match trimmed.find('#') {
        Some(idx) => (&trimmed[..idx], Some(&trimmed[idx + 1..])),
        None => (trimmed, None),
    };
    let (base_raw, query_opt) = match before_frag.find('?') {
        Some(idx) => (&before_frag[..idx], Some(&before_frag[idx + 1..])),
        None => (before_frag, None),
    };
    let host = extract_host_lower(base_raw);
    let base = if is_amazon_host(&host) {
        strip_amazon_ref_path(base_raw)
    } else {
        base_raw
    };
    let mut out = String::with_capacity(trimmed.len());
    out.push_str(base);

    if let Some(query) = query_opt {
        let mut kept: Vec<&str> = Vec::new();
        for pair in query.split('&') {
            if pair.is_empty() {
                continue;
            }
            let key = pair.split('=').next().unwrap_or(pair);
            let key_lower = key.to_lowercase();
            if !should_strip_param(&key_lower, &host, extra_strip) {
                kept.push(pair);
            }
        }
        if !kept.is_empty() {
            out.push('?');
            out.push_str(&kept.join("&"));
        }
    }
    if let Some(frag) = frag_opt {
        out.push('#');
        out.push_str(frag);
    }
    out
}

/// Returns `true` if cleaning `raw` would remove any tracking parameters or `/ref=` suffix.
pub fn has_tracking_params(raw: &str, extra_strip: &[String]) -> bool {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return false;
    }
    clean_url(trimmed, extra_strip) != trimmed
}

/// Cleans all `http://` and `https://` URLs embedded inside free text while preserving surrounding text.
pub fn clean_urls_in_text(text: &str, extra_strip: &[String]) -> String {
    let bytes = text.as_bytes();
    let n = bytes.len();
    let mut out = String::with_capacity(n);
    let mut i = 0usize;

    while i < n {
        let prefix_len = if i + 8 <= n && bytes[i..i + 8].eq_ignore_ascii_case(b"https://") {
            8
        } else if i + 7 <= n && bytes[i..i + 7].eq_ignore_ascii_case(b"http://") {
            7
        } else {
            let ch = text[i..].chars().next().unwrap();
            out.push(ch);
            i += ch.len_utf8();
            continue;
        };

        let mut end = i + prefix_len;
        while end < n {
            let ch = text[end..].chars().next().unwrap();
            if ch.is_whitespace() || matches!(ch, '<' | '>' | '"' | '\'' | '`') {
                break;
            }
            end += ch.len_utf8();
        }

        let raw_span = &text[i..end];
        let trimmed_url = trim_url_tail(raw_span);
        let tail = &raw_span[trimmed_url.len()..];
        let cleaned = clean_url(trimmed_url, extra_strip);
        out.push_str(&cleaned);
        out.push_str(tail);
        i = end;
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cleans_youtube_amazon_twitter_and_utm_urls() {
        let yt = "https://youtu.be/dQw4w9WgXcQ?si=abc123XYZ&t=42";
        assert_eq!(clean_url(yt, &[]), "https://youtu.be/dQw4w9WgXcQ?t=42");

        let amz = "https://www.amazon.com/dp/B09G9FPHY6/ref=sr_1_1?qid=170000&sr=8-1&tag=aff-20";
        assert_eq!(clean_url(amz, &[]), "https://www.amazon.com/dp/B09G9FPHY6");

        let tw = "https://x.com/rustlang/status/123456?s=20&t=abcdef";
        assert_eq!(clean_url(tw, &[]), "https://x.com/rustlang/status/123456");

        let blog = "https://example.org/post?id=9&utm_source=x&fbclid=zzz#sec2";
        assert_eq!(clean_url(blog, &[]), "https://example.org/post?id=9#sec2");
        assert!(has_tracking_params(blog, &[]));
        assert!(!has_tracking_params("https://example.org/post?id=9#sec2", &[]));
    }

    #[test]
    fn cleans_embedded_urls_in_paragraph_preserving_punctuation() {
        let msg = "Check https://example.com/a?utm_medium=chat&page=2, and https://youtu.be/xyz?si=999!";
        let cleaned = clean_urls_in_text(msg, &[]);
        assert_eq!(cleaned, "Check https://example.com/a?page=2, and https://youtu.be/xyz!");
    }
}
