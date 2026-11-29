//! Scientific calculator, expression evaluator, and equation solver
//! (`wm-engine::calc_engine`).
//!
//! Pure `std` Rust implementation with zero external crates:
//! - Full operator precedence (`+`, `-`, `*`, `/`, `%`, `^`, unary `+/-`, postfix `!` and `%`)
//! - Implicit multiplication (`2(3+4)`, `2pi`, `3sin(30)`, `2x`)
//! - Context-aware percentages (`200 + 15% = 230`, `50% = 0.5`, `200 * 10% = 20`)
//! - Scientific functions (trig in degrees/radians, hyperbolic, logs, roots, combinatorics)
//! - Arabic-Indic digit (`٠١٢٣٤٥٦٧٨٩`) and Unicode operator (`×`, `÷`, `−`, `√`, `²`, `³`) support
//! - Equation routing & solver (linear, quadratic real/complex, and general real root finder)

use std::f64::consts::{E, PI, TAU};

const PHI: f64 = 1.618_033_988_749_895;
const MAX_PARSE_DEPTH: usize = 64;

#[derive(Debug, Clone, PartialEq)]
enum Token {
    Number(f64),
    Ident(String),
    Plus,
    Minus,
    Star,
    Slash,
    Percent,
    Caret,
    Bang,
    LParen,
    RParen,
    Comma,
}

fn normalize_expression(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len() + 12);
    for ch in raw.chars() {
        match ch {
            '٠' | '۰' => out.push('0'),
            '١' | '۱' => out.push('1'),
            '٢' | '۲' => out.push('2'),
            '٣' | '۳' => out.push('3'),
            '٤' | '۴' => out.push('4'),
            '٥' | '۵' => out.push('5'),
            '٦' | '۶' => out.push('6'),
            '٧' | '۷' => out.push('7'),
            '٨' | '۸' => out.push('8'),
            '٩' | '۹' => out.push('9'),
            '٫' => out.push('.'),
            '×' | '·' | '∗' => out.push('*'),
            '÷' => out.push('/'),
            '−' | '–' | '—' => out.push('-'),
            '²' => out.push_str("^2"),
            '³' => out.push_str("^3"),
            '√' => out.push_str(" sqrt "),
            'π' | 'Π' => out.push_str(" pi "),
            'τ' => out.push_str(" tau "),
            'φ' | 'Φ' => out.push_str(" phi "),
            '،' => out.push(','),
            '_' => {}
            _ => out.push(ch),
        }
    }
    out
}

fn tokenize(input: &str) -> Option<Vec<Token>> {
    let norm = normalize_expression(input);
    let chars: Vec<char> = norm.chars().collect();
    let n = chars.len();
    let mut tokens = Vec::with_capacity(n / 2 + 4);
    let mut i = 0;

    while i < n {
        let c = chars[i];
        if c.is_whitespace() {
            i += 1;
            continue;
        }
        if c.is_ascii_digit() || (c == '.' && i + 1 < n && chars[i + 1].is_ascii_digit()) {
            let start = i;
            let mut has_dot = false;
            while i < n && (chars[i].is_ascii_digit() || (chars[i] == '.' && !has_dot)) {
                if chars[i] == '.' {
                    has_dot = true;
                }
                i += 1;
            }
            if i < n && (chars[i] == 'e' || chars[i] == 'E') {
                let mut exp_i = i + 1;
                if exp_i < n && (chars[exp_i] == '+' || chars[exp_i] == '-') {
                    exp_i += 1;
                }
                if exp_i < n && chars[exp_i].is_ascii_digit() {
                    i = exp_i;
                    while i < n && chars[i].is_ascii_digit() {
                        i += 1;
                    }
                }
            }
            let num_str: String = chars[start..i].iter().collect();
            let val = num_str.parse::<f64>().ok()?;
            tokens.push(Token::Number(val));
            continue;
        }
        if c.is_alphabetic() {
            let start = i;
            while i < n && chars[i].is_alphanumeric() {
                i += 1;
            }
            let ident: String = chars[start..i].iter().collect();
            tokens.push(Token::Ident(ident.to_lowercase()));
            continue;
        }
        match c {
            '+' => tokens.push(Token::Plus),
            '-' => tokens.push(Token::Minus),
            '*' => tokens.push(Token::Star),
            '/' => tokens.push(Token::Slash),
            '%' => tokens.push(Token::Percent),
            '^' => tokens.push(Token::Caret),
            '!' => tokens.push(Token::Bang),
            '(' | '[' => tokens.push(Token::LParen),
            ')' | ']' => tokens.push(Token::RParen),
            ',' => tokens.push(Token::Comma),
            _ => return None,
        }
        i += 1;
    }

    if tokens.is_empty() {
        return None;
    }
    Some(tokens)
}

fn is_known_function(name: &str) -> bool {
    matches!(
        name,
        "sin"
            | "cos"
            | "tan"
            | "asin"
            | "acos"
            | "atan"
            | "atan2"
            | "csc"
            | "sec"
            | "cot"
            | "sinh"
            | "cosh"
            | "tanh"
            | "asinh"
            | "acosh"
            | "atanh"
            | "ln"
            | "log"
            | "log10"
            | "log2"
            | "exp"
            | "sqrt"
            | "cbrt"
            | "abs"
            | "floor"
            | "ceil"
            | "round"
            | "trunc"
            | "sign"
            | "min"
            | "max"
            | "pow"
            | "hypot"
            | "deg"
            | "rad"
            | "fact"
            | "gcd"
            | "lcm"
            | "ncr"
            | "npr"
    )
}

fn constant_value(name: &str) -> Option<f64> {
    match name {
        "pi" => Some(PI),
        "e" => Some(E),
        "tau" => Some(TAU),
        "phi" => Some(PHI),
        _ => None,
    }
}

fn factorial(x: f64) -> Option<f64> {
    if !x.is_finite() || x < 0.0 || x > 170.0 || (x - x.round()).abs() > 1e-12 {
        return None;
    }
    let n = x.round() as u64;
    let mut acc = 1.0_f64;
    for k in 2..=n {
        acc *= k as f64;
    }
    if acc.is_finite() { Some(acc) } else { None }
}

fn gcd_i64(mut a: i64, mut b: i64) -> i64 {
    a = a.abs();
    b = b.abs();
    while b != 0 {
        let t = a % b;
        a = b;
        b = t;
    }
    a
}

struct Parser<'a> {
    tokens: &'a [Token],
    pos: usize,
    use_degrees: bool,
    var_binding: Option<(&'a str, f64)>,
    depth: usize,
}

impl<'a> Parser<'a> {
    fn peek(&self) -> Option<&'a Token> {
        self.tokens.get(self.pos)
    }

    fn peek_next(&self) -> Option<&'a Token> {
        self.tokens.get(self.pos + 1)
    }

    fn next(&mut self) -> Option<&'a Token> {
        let tok = self.tokens.get(self.pos)?;
        self.pos += 1;
        Some(tok)
    }

    fn can_start_primary(tok: Option<&Token>) -> bool {
        matches!(tok, Some(Token::Number(_)) | Some(Token::Ident(_)) | Some(Token::LParen))
    }

    fn parse_expr(&mut self) -> Option<f64> {
        if self.depth >= MAX_PARSE_DEPTH {
            return None;
        }
        self.depth += 1;
        let res = self.parse_add_sub();
        self.depth -= 1;
        res
    }

    fn parse_add_sub(&mut self) -> Option<f64> {
        let (mut lhs, _) = self.parse_mul_div()?;
        while let Some(tok) = self.peek() {
            match tok {
                Token::Plus => {
                    self.pos += 1;
                    let (rhs, is_pct) = self.parse_mul_div()?;
                    lhs = if is_pct { lhs + lhs * rhs } else { lhs + rhs };
                }
                Token::Minus => {
                    self.pos += 1;
                    let (rhs, is_pct) = self.parse_mul_div()?;
                    lhs = if is_pct { lhs - lhs * rhs } else { lhs - rhs };
                }
                _ => break,
            }
        }
        if lhs.is_finite() { Some(lhs) } else { None }
    }

    fn parse_mul_div(&mut self) -> Option<(f64, bool)> {
        let (mut lhs, mut is_pct) = self.parse_power()?;
        loop {
            match self.peek() {
                Some(Token::Star) => {
                    self.pos += 1;
                    let (rhs, _) = self.parse_power()?;
                    lhs *= rhs;
                    is_pct = false;
                }
                Some(Token::Slash) => {
                    self.pos += 1;
                    let (rhs, _) = self.parse_power()?;
                    if rhs == 0.0 {
                        return None;
                    }
                    lhs /= rhs;
                    is_pct = false;
                }
                Some(Token::Percent) if Self::can_start_primary(self.peek_next()) => {
                    self.pos += 1;
                    let (rhs, _) = self.parse_power()?;
                    if rhs == 0.0 {
                        return None;
                    }
                    lhs %= rhs;
                    is_pct = false;
                }
                Some(Token::LParen) | Some(Token::Ident(_)) => {
                    let (rhs, _) = self.parse_power()?;
                    lhs *= rhs;
                    is_pct = false;
                }
                _ => break,
            }
        }
        if lhs.is_finite() { Some((lhs, is_pct)) } else { None }
    }

    fn parse_power(&mut self) -> Option<(f64, bool)> {
        let (base, is_pct) = self.parse_unary()?;
        if matches!(self.peek(), Some(Token::Caret)) {
            self.pos += 1;
            let (exp, _) = self.parse_power()?;
            let val = base.powf(exp);
            if val.is_finite() {
                return Some((val, false));
            }
            return None;
        }
        Some((base, is_pct))
    }

    fn parse_unary(&mut self) -> Option<(f64, bool)> {
        match self.peek() {
            Some(Token::Plus) => {
                self.pos += 1;
                self.parse_unary()
            }
            Some(Token::Minus) => {
                self.pos += 1;
                let (val, is_pct) = self.parse_power()?;
                Some((-val, is_pct))
            }
            _ => self.parse_postfix(),
        }
    }

    fn parse_postfix(&mut self) -> Option<(f64, bool)> {
        let mut val = self.parse_primary()?;
        let mut is_pct = false;
        loop {
            match self.peek() {
                Some(Token::Bang) => {
                    self.pos += 1;
                    val = factorial(val)?;
                    is_pct = false;
                }
                Some(Token::Percent) if !Self::can_start_primary(self.peek_next()) => {
                    self.pos += 1;
                    val /= 100.0;
                    is_pct = true;
                }
                _ => break,
            }
        }
        if val.is_finite() { Some((val, is_pct)) } else { None }
    }

    fn parse_primary(&mut self) -> Option<f64> {
        match self.next()? {
            Token::Number(n) => Some(*n),
            Token::LParen => {
                let val = self.parse_expr()?;
                if !matches!(self.next(), Some(Token::RParen)) {
                    return None;
                }
                Some(val)
            }
            Token::Ident(name) => {
                if is_known_function(name) {
                    if matches!(self.peek(), Some(Token::LParen)) {
                        self.pos += 1;
                        let mut args = Vec::with_capacity(2);
                        if !matches!(self.peek(), Some(Token::RParen)) {
                            loop {
                                args.push(self.parse_expr()?);
                                if matches!(self.peek(), Some(Token::Comma)) {
                                    self.pos += 1;
                                } else {
                                    break;
                                }
                            }
                        }
                        if !matches!(self.next(), Some(Token::RParen)) {
                            return None;
                        }
                        return self.eval_function(name, &args);
                    }
                    let (arg, _) = self.parse_unary()?;
                    return self.eval_function(name, &[arg]);
                }
                if let Some((vname, vval)) = self.var_binding {
                    if name == vname {
                        return Some(vval);
                    }
                }
                constant_value(name)
            }
            _ => None,
        }
    }

    fn eval_function(&self, name: &str, args: &[f64]) -> Option<f64> {
        let to_rad = |a: f64| if self.use_degrees { a.to_radians() } else { a };
        let from_rad = |a: f64| if self.use_degrees { a.to_degrees() } else { a };

        let val = match (name, args) {
            ("sin", [x]) => to_rad(*x).sin(),
            ("cos", [x]) => to_rad(*x).cos(),
            ("tan", [x]) => {
                let r = to_rad(*x);
                if r.cos().abs() < 1e-14 { return None; }
                r.tan()
            }
            ("csc", [x]) => {
                let s = to_rad(*x).sin();
                if s.abs() < 1e-14 { return None; }
                1.0 / s
            }
            ("sec", [x]) => {
                let c = to_rad(*x).cos();
                if c.abs() < 1e-14 { return None; }
                1.0 / c
            }
            ("cot", [x]) => {
                let s = to_rad(*x).sin();
                if s.abs() < 1e-14 { return None; }
                to_rad(*x).cos() / s
            }
            ("asin", [x]) => {
                if !(-1.0..=1.0).contains(x) { return None; }
                from_rad(x.asin())
            }
            ("acos", [x]) => {
                if !(-1.0..=1.0).contains(x) { return None; }
                from_rad(x.acos())
            }
            ("atan", [x]) => from_rad(x.atan()),
            ("atan2", [y, x]) => from_rad(y.atan2(*x)),
            ("sinh", [x]) => x.sinh(),
            ("cosh", [x]) => x.cosh(),
            ("tanh", [x]) => x.tanh(),
            ("asinh", [x]) => x.asinh(),
            ("acosh", [x]) => {
                if *x < 1.0 { return None; }
                x.acosh()
            }
            ("atanh", [x]) => {
                if *x <= -1.0 || *x >= 1.0 { return None; }
                x.atanh()
            }
            ("ln", [x]) => {
                if *x <= 0.0 { return None; }
                x.ln()
            }
            ("log" | "log10", [x]) => {
                if *x <= 0.0 { return None; }
                x.log10()
            }
            ("log", [x, base]) => {
                if *x <= 0.0 || *base <= 0.0 || (*base - 1.0).abs() < 1e-15 {
                    return None;
                }
                x.ln() / base.ln()
            }
            ("log2", [x]) => {
                if *x <= 0.0 { return None; }
                x.log2()
            }
            ("exp", [x]) => x.exp(),
            ("sqrt", [x]) => {
                if *x < 0.0 { return None; }
                x.sqrt()
            }
            ("cbrt", [x]) => x.cbrt(),
            ("abs", [x]) => x.abs(),
            ("floor", [x]) => x.floor(),
            ("ceil", [x]) => x.ceil(),
            ("trunc", [x]) => x.trunc(),
            ("sign", [x]) => {
                if *x > 0.0 { 1.0 } else if *x < 0.0 { -1.0 } else { 0.0 }
            }
            ("round", [x]) => x.round(),
            ("round", [x, digits]) => {
                let d = digits.round().clamp(0.0, 12.0) as i32;
                let factor = 10.0_f64.powi(d);
                (x * factor).round() / factor
            }
            ("pow", [a, b]) => a.powf(*b),
            ("hypot", [a, b]) => a.hypot(*b),
            ("deg", [x]) => x.to_degrees(),
            ("rad", [x]) => x.to_radians(),
            ("fact", [x]) => factorial(*x)?,
            ("min", xs) if !xs.is_empty() => {
                xs.iter().copied().fold(f64::INFINITY, f64::min)
            }
            ("max", xs) if !xs.is_empty() => {
                xs.iter().copied().fold(f64::NEG_INFINITY, f64::max)
            }
            ("gcd", [a, b]) => gcd_i64(a.round() as i64, b.round() as i64) as f64,
            ("lcm", [a, b]) => {
                let ai = a.round() as i64;
                let bi = b.round() as i64;
                if ai == 0 || bi == 0 {
                    0.0
                } else {
                    ((ai / gcd_i64(ai, bi)).saturating_mul(bi)).abs() as f64
                }
            }
            ("ncr", [n, r]) => {
                let ni = n.round();
                let ri = r.round();
                if ri < 0.0 || ri > ni || ni > 170.0 {
                    return None;
                }
                factorial(ni)? / (factorial(ri)? * factorial(ni - ri)?)
            }
            ("npr", [n, r]) => {
                let ni = n.round();
                let ri = r.round();
                if ri < 0.0 || ri > ni || ni > 170.0 {
                    return None;
                }
                factorial(ni)? / factorial(ni - ri)?
            }
            _ => return None,
        };
        if val.is_finite() { Some(val) } else { None }
    }
}

fn evaluate_tokens(tokens: &[Token], use_degrees: bool, var_binding: Option<(&str, f64)>) -> Option<f64> {
    let mut parser = Parser {
        tokens,
        pos: 0,
        use_degrees,
        var_binding,
        depth: 0,
    };
    let val = parser.parse_expr()?;
    if parser.pos != tokens.len() || !val.is_finite() {
        return None;
    }
    Some(val)
}

/// Evaluates a mathematical expression and returns its finite `f64` value.
pub fn evaluate(expr: &str, use_degrees: bool) -> Option<f64> {
    let trimmed = expr.trim().trim_end_matches('=').trim();
    if trimmed.is_empty() {
        return None;
    }
    let tokens = tokenize(trimmed)?;
    evaluate_tokens(&tokens, use_degrees, None)
}

/// Formats a floating-point result cleanly without IEEE-754 representation noise.
pub fn format_number(raw: f64) -> Option<String> {
    if !raw.is_finite() {
        return None;
    }
    let val = if raw.abs() < 1e-12 { 0.0 } else { raw };
    if val == 0.0 {
        return Some("0".to_owned());
    }
    let rounded_int = val.round();
    if val.abs() < 1e15 && (val - rounded_int).abs() < 1e-11 * (1.0 + val.abs()) {
        return Some(format!("{}", rounded_int as i64));
    }
    if val.abs() >= 1e12 || val.abs() < 1e-7 {
        let sci = format!("{val:.8e}");
        if let Some((mant, exp)) = sci.split_once('e') {
            let trimmed = mant.trim_end_matches('0').trim_end_matches('.');
            return Some(format!("{trimmed}e{exp}"));
        }
        return Some(sci);
    }
    let s = format!("{val:.10}");
    let trimmed = s.trim_end_matches('0').trim_end_matches('.');
    Some(if trimmed == "-0" { "0".to_owned() } else { trimmed.to_owned() })
}

/// Evaluates an expression and returns a cleanly formatted string.
pub fn evaluate_formatted(expr: &str, use_degrees: bool) -> Option<String> {
    format_number(evaluate(expr, use_degrees)?)
}

fn find_single_variable(lhs: &[Token], rhs: &[Token]) -> Option<String> {
    let mut found: Option<String> = None;
    for tok in lhs.iter().chain(rhs.iter()) {
        if let Token::Ident(name) = tok {
            if is_known_function(name) || constant_value(name).is_some() {
                continue;
            }
            match &found {
                None => found = Some(name.clone()),
                Some(existing) if existing == name => {}
                Some(_) => return None,
            }
        }
    }
    found
}

/// Solves a single-variable equation `LHS = RHS` (linear, quadratic, or general numeric root).
pub fn solve_equation(equation: &str, use_degrees: bool) -> Option<String> {
    let parts: Vec<&str> = equation.split('=').collect();
    if parts.len() != 2 {
        return None;
    }
    let lhs_str = parts[0].trim();
    let rhs_str = parts[1].trim();
    if lhs_str.is_empty() || rhs_str.is_empty() {
        return None;
    }
    let lhs = tokenize(lhs_str)?;
    let rhs = tokenize(rhs_str)?;
    let var = find_single_variable(&lhs, &rhs)?;

    let eval_diff = |v: f64| -> Option<f64> {
        let l = evaluate_tokens(&lhs, use_degrees, Some((var.as_str(), v)))?;
        let r = evaluate_tokens(&rhs, use_degrees, Some((var.as_str(), v)))?;
        let d = l - r;
        if d.is_finite() { Some(d) } else { None }
    };

    if let (Some(c), Some(y1), Some(ym1), Some(y2), Some(ym2), Some(y3)) = (
        eval_diff(0.0),
        eval_diff(1.0),
        eval_diff(-1.0),
        eval_diff(2.0),
        eval_diff(-2.0),
        eval_diff(3.5),
    ) {
        let a_lin = y1 - c;
        let lin_scale = 1.0 + c.abs() + y1.abs() + y2.abs() + y3.abs();
        if a_lin.abs() > 1e-12
            && (ym1 - (c - a_lin)).abs() < 1e-7 * lin_scale
            && (y2 - (c + 2.0 * a_lin)).abs() < 1e-7 * lin_scale
            && (y3 - (c + 3.5 * a_lin)).abs() < 1e-7 * lin_scale
        {
            let root = -c / a_lin;
            if eval_diff(root).map_or(false, |d| d.abs() < 1e-6 * lin_scale) {
                return Some(format!("{var} = {}", format_number(root)?));
            }
        }

        let a = (y1 + ym1 - 2.0 * c) * 0.5;
        let b = (y1 - ym1) * 0.5;
        let quad_scale = 1.0 + c.abs() + y2.abs() + ym2.abs() + y3.abs();
        let quad_at = |x: f64| a * x * x + b * x + c;
        if a.abs() > 1e-12
            && (quad_at(2.0) - y2).abs() < 1e-6 * quad_scale
            && (quad_at(-2.0) - ym2).abs() < 1e-6 * quad_scale
            && (quad_at(3.5) - y3).abs() < 1e-6 * quad_scale
        {
            let disc = b * b - 4.0 * a * c;
            if disc.abs() < 1e-11 * quad_scale {
                let r = -b / (2.0 * a);
                return Some(format!("{var} = {}", format_number(r)?));
            } else if disc > 0.0 {
                let sq = disc.sqrt();
                let mut r1 = (-b + sq) / (2.0 * a);
                let mut r2 = (-b - sq) / (2.0 * a);
                if r1 < r2 {
                    std::mem::swap(&mut r1, &mut r2);
                }
                return Some(format!(
                    "{var} = {}, {}",
                    format_number(r1)?,
                    format_number(r2)?
                ));
            } else {
                let re = -b / (2.0 * a);
                let im = (-disc).sqrt() / (2.0 * a).abs();
                return Some(format!(
                    "{var} = {} ± {}i",
                    format_number(re)?,
                    format_number(im)?
                ));
            }
        }
    }

    let grid: &[f64] = &[
        -1000.0, -250.0, -50.0, -20.0, -10.0, -5.0, -2.0, -1.0, -0.5, 0.0,
        0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 250.0, 1000.0,
    ];
    let mut prev: Option<(f64, f64)> = None;
    for &gx in grid {
        let Some(gy) = eval_diff(gx) else {
            prev = None;
            continue;
        };
        if gy.abs() < 1e-9 {
            return Some(format!("{var} = {}", format_number(gx)?));
        }
        if let Some((px, py)) = prev {
            if (py < 0.0 && gy > 0.0) || (py > 0.0 && gy < 0.0) {
                let mut lo = px;
                let mut hi = gx;
                let mut f_lo = py;
                for _ in 0..80 {
                    let mid = 0.5 * (lo + hi);
                    let Some(f_mid) = eval_diff(mid) else {
                        break;
                    };
                    if f_mid.abs() < 1e-12 || (hi - lo).abs() < 1e-12 {
                        lo = mid;
                        hi = mid;
                        break;
                    }
                    if (f_lo < 0.0 && f_mid < 0.0) || (f_lo > 0.0 && f_mid > 0.0) {
                        lo = mid;
                        f_lo = f_mid;
                    } else {
                        hi = mid;
                    }
                }
                let root = 0.5 * (lo + hi);
                if eval_diff(root).map_or(false, |d| d.abs() < 1e-6) {
                    return Some(format!("{var} = {}", format_number(root)?));
                }
            }
        }
        prev = Some((gx, gy));
    }

    None
}

/// Routes an input string to either the equation solver (`a*x + b = c`) or direct expression evaluator.
pub fn route_and_solve(input: &str, use_degrees: bool) -> Option<String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return None;
    }
    if let Some(eq_idx) = trimmed.find('=') {
        let rhs = trimmed[eq_idx + 1..].trim();
        if !rhs.is_empty() && !rhs.contains('=') {
            if let Some(sol) = solve_equation(trimmed, use_degrees) {
                return Some(sol);
            }
        }
    }
    evaluate_formatted(trimmed, use_degrees)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn arithmetic_precedence_and_formatting() {
        assert_eq!(evaluate_formatted("2 + 3 * 4", true).as_deref(), Some("14"));
        assert_eq!(evaluate_formatted("2^3^2", true).as_deref(), Some("512"));
        assert_eq!(evaluate_formatted("0.1 + 0.2", true).as_deref(), Some("0.3"));
        assert_eq!(evaluate_formatted("2(3 + 4)", true).as_deref(), Some("14"));
        assert_eq!(evaluate_formatted("200 + 15%", true).as_deref(), Some("230"));
        assert_eq!(evaluate_formatted("10 % 3", true).as_deref(), Some("1"));
        assert_eq!(evaluate_formatted("5!", true).as_deref(), Some("120"));
    }

    #[test]
    fn arabic_digits_and_scientific_functions() {
        assert_eq!(evaluate_formatted("١٢ × ٣ + ٤", true).as_deref(), Some("40"));
        assert_eq!(evaluate_formatted("sin(30)", true).as_deref(), Some("0.5"));
        assert_eq!(evaluate_formatted("√144 + 3²", true).as_deref(), Some("21"));
        assert_eq!(evaluate_formatted("2√9", true).as_deref(), Some("6"));
        assert_eq!(evaluate_formatted("log(1000)", true).as_deref(), Some("3"));
    }

    #[test]
    fn linear_quadratic_and_nonlinear_equations() {
        assert_eq!(route_and_solve("2x + 4 = 10", true).as_deref(), Some("x = 3"));
        assert_eq!(route_and_solve("x^2 - 5x + 6 = 0", true).as_deref(), Some("x = 3, 2"));
        assert_eq!(route_and_solve("x^2 + 1 = 0", true).as_deref(), Some("x = 0 ± 1i"));
        assert_eq!(route_and_solve("2^x = 16", true).as_deref(), Some("x = 4"));
        assert_eq!(route_and_solve("25 * 4 =", true).as_deref(), Some("100"));
    }
}
