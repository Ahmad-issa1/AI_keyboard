//! High-speed snippet trigger matcher and fuzzy search engine
//! (`wm-engine::snippet_matcher`).
//!
//! Keeps snippet triggers, titles, and bodies indexed in Rust native memory with:
//! - Longest-trigger suffix matching at cursor position with exact UTF-16 lengths
//! - Safe boundary checking (prevents `/sig` from expanding inside URLs)
//! - Arabic diacritic & letter normalization (`أ إ آ -> ا`, `ى -> ي`, `ة -> ه`)
//! - Fast ranked search across trigger, title, and body with 1-edit typo tolerance

struct SnippetEntry {
    index: i32,
    trigger_chars: Vec<char>,
    trigger_norm: String,
    title_norm: String,
    body_norm: String,
}

pub struct SnippetIndex {
    entries: Vec<SnippetEntry>,
    trigger_order: Vec<usize>,
    max_trigger_chars: usize,
}

fn normalize_search_text(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    for ch in s.chars() {
        if matches!(ch, '\u{064B}'..='\u{065F}' | '\u{0670}' | '\u{0640}') {
            continue;
        }
        match ch {
            'أ' | 'إ' | 'آ' => out.push('ا'),
            'ى' => out.push('ي'),
            'ة' => out.push('ه'),
            _ => {
                for lc in ch.to_lowercase() {
                    out.push(lc);
                }
            }
        }
    }
    out
}

#[inline]
fn is_word_char(c: char) -> bool {
    c.is_alphanumeric() || c == '_'
}

fn chars_case_eq(a: char, b: char) -> bool {
    if a == b {
        return true;
    }
    let mut la = a.to_lowercase();
    let mut lb = b.to_lowercase();
    loop {
        match (la.next(), lb.next()) {
            (Some(ca), Some(cb)) if ca == cb => continue,
            (None, None) => return true,
            _ => return false,
        }
    }
}

fn is_one_edit_away_str(a: &[char], b_str: &str) -> bool {
    let a_len = a.len();
    let b_bytes = b_str.len();
    if b_bytes + 4 < a_len || b_bytes > a_len * 4 + 4 {
        return false;
    }
    let b: Vec<char> = b_str.chars().collect();
    let b_len = b.len();
    let diff = a_len as isize - b_len as isize;
    if !(-1..=1).contains(&diff) {
        return false;
    }
    if diff == 0 {
        let mut mismatches = 0usize;
        let mut swap_ok = false;
        for i in 0..a_len {
            if a[i] != b[i] {
                mismatches += 1;
                if mismatches == 2 {
                    swap_ok = a[i] == b[i - 1] && a[i - 1] == b[i];
                }
                if mismatches > 2 {
                    return false;
                }
            }
        }
        return mismatches == 1 || (mismatches == 2 && swap_ok);
    }
    let (short, long) = if a_len < b_len { (a, b.as_slice()) } else { (b.as_slice(), a) };
    let (mut i, mut j) = (0usize, 0usize);
    let mut skipped = false;
    while i < short.len() && j < long.len() {
        if short[i] == long[j] {
            i += 1;
            j += 1;
        } else {
            if skipped {
                return false;
            }
            skipped = true;
            j += 1;
        }
    }
    true
}

impl SnippetIndex {
    pub fn new(triggers: &[String], titles: &[String], bodies: &[String]) -> Self {
        let count = triggers.len().max(titles.len()).max(bodies.len());
        let mut entries = Vec::with_capacity(count);
        let mut trigger_order = Vec::new();
        let mut max_trigger_chars = 0usize;

        for i in 0..count {
            let trig_raw = triggers.get(i).map(|s| s.trim()).unwrap_or("");
            let title_raw = titles.get(i).map(|s| s.as_str()).unwrap_or("");
            let body_raw = bodies.get(i).map(|s| s.as_str()).unwrap_or("");
            let trigger_chars: Vec<char> = trig_raw.chars().collect();
            if !trigger_chars.is_empty() {
                max_trigger_chars = max_trigger_chars.max(trigger_chars.len());
                trigger_order.push(i);
            }
            entries.push(SnippetEntry {
                index: i as i32,
                trigger_chars,
                trigger_norm: normalize_search_text(trig_raw),
                title_norm: normalize_search_text(title_raw),
                body_norm: normalize_search_text(body_raw),
            });
        }

        trigger_order.sort_by(|&a, &b| {
            entries[b]
                .trigger_chars
                .len()
                .cmp(&entries[a].trigger_chars.len())
                .then_with(|| a.cmp(&b))
        });

        Self {
            entries,
            trigger_order,
            max_trigger_chars,
        }
    }

    pub fn match_trigger_at_end(&self, text_before_cursor: &str) -> Option<(i32, i32)> {
        if text_before_cursor.is_empty() || self.trigger_order.is_empty() {
            return None;
        }
        let needed = self.max_trigger_chars + 1;
        let mut tail_rev: Vec<char> = text_before_cursor.chars().rev().take(needed).collect();
        tail_rev.reverse();
        let tail = tail_rev;
        let t_len = tail.len();

        for &entry_idx in &self.trigger_order {
            let entry = &self.entries[entry_idx];
            let k = entry.trigger_chars.len();
            if k == 0 || k > t_len {
                continue;
            }
            let start = t_len - k;
            let matched = entry
                .trigger_chars
                .iter()
                .zip(tail[start..].iter())
                .all(|(&tc, &sc)| chars_case_eq(tc, sc));
            if !matched {
                continue;
            }
            if start > 0 {
                let prev = tail[start - 1];
                let first_trig = entry.trigger_chars[0];
                if is_word_char(first_trig) {
                    if is_word_char(prev) {
                        continue;
                    }
                } else if !(prev.is_whitespace() || matches!(prev, '(' | '[' | '{' | '"' | '\'')) {
                    continue;
                }
            }
            let utf16_len: usize = tail[start..].iter().map(|c| c.len_utf16()).sum();
            return Some((entry.index, utf16_len as i32));
        }
        None
    }

    pub fn search(&self, query: &str, limit: usize) -> Vec<i32> {
        let q_norm = normalize_search_text(query.trim());
        if q_norm.is_empty() || limit == 0 {
            return Vec::new();
        }
        let tokens: Vec<&str> = q_norm.split_whitespace().collect();
        if tokens.is_empty() {
            return Vec::new();
        }
        let q_chars: Vec<char> = q_norm.chars().collect();

        let mut scored: Vec<(i32, i32)> = Vec::new();
        for entry in &self.entries {
            let mut score = 0i32;

            if !entry.trigger_norm.is_empty() {
                if entry.trigger_norm == q_norm {
                    score += 1000;
                } else if entry.trigger_norm.starts_with(&q_norm) {
                    score += 600;
                } else if entry.trigger_norm.contains(&q_norm) {
                    score += 200;
                } else if q_chars.len() >= 4 && is_one_edit_away_str(&q_chars, &entry.trigger_norm) {
                    score += 150;
                }
            }
            if !entry.title_norm.is_empty() {
                if entry.title_norm == q_norm {
                    score += 400;
                } else if entry.title_norm.starts_with(&q_norm) {
                    score += 250;
                } else if entry.title_norm.contains(&q_norm) {
                    score += 120;
                }
            }
            let mut all_tokens_hit = true;
            for &tok in &tokens {
                if entry.trigger_norm.contains(tok) {
                    score += 90;
                } else if entry.title_norm.contains(tok) {
                    score += 60;
                } else if entry.body_norm.contains(tok) {
                    score += 40;
                } else {
                    all_tokens_hit = false;
                }
            }
            if all_tokens_hit && tokens.len() > 1 {
                score += 100;
            }
            if score > 0 {
                scored.push((entry.index, score));
            }
        }
        scored.sort_unstable_by(|a, b| b.1.cmp(&a.1).then_with(|| a.0.cmp(&b.0)));
        scored.truncate(limit);
        scored.into_iter().map(|(idx, _)| idx).collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_snippets() -> SnippetIndex {
        SnippetIndex::new(
            &["/mail".to_owned(), "/mailto".to_owned(), "addr".to_owned(), "/سلام".to_owned()],
            &["Personal Email".to_owned(), "Work Email".to_owned(), "Home Address".to_owned(), "تحية عربية".to_owned()],
            &["ahmad@example.com".to_owned(), "work@example.com".to_owned(), "Tartus, Syria".to_owned(), "السلام عليكم ورحمة الله وبركاته".to_owned()],
        )
    }

    #[test]
    fn greedy_trigger_matching_and_url_boundary_protection() {
        let idx = sample_snippets();
        assert_eq!(idx.match_trigger_at_end("Hello /mailto"), Some((1, 7)));
        assert_eq!(idx.match_trigger_at_end("Hello /mail"), Some((0, 5)));
        assert_eq!(idx.match_trigger_at_end("https://example.com/mail"), None);
        assert_eq!(idx.match_trigger_at_end("myaddr"), None);
        assert_eq!(idx.match_trigger_at_end("my addr"), Some((2, 4)));
        assert_eq!(idx.match_trigger_at_end("أهلاً /سلام"), Some((3, 5)));
    }

    #[test]
    fn ranked_search_with_arabic_normalization_and_fuzzy_typo() {
        let idx = sample_snippets();
        assert_eq!(idx.search("تحيه", 4)[0], 3);
        assert_eq!(idx.search("/mial", 4)[0], 0);
        assert_eq!(idx.search("tartus", 4)[0], 2);
    }
}
