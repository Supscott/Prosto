//! Regex rules with a lookahead or a backreference (`src/lookaround.rs`).
use adblock_jni::core::*;
use adblock_jni::lookaround::{skeleton, Check};

const DOC: i32 = 1;
const FRAME: i32 = 2;
const IMAGE: i32 = 3;
const SCRIPT: i32 = 5;
const XHR: i32 = 8;
const PAGE: &str = "https://page.example/";

fn engine(rules: &str) -> Engine {
    from_lists(vec![rules.to_string()], &[]).expect("engine")
}

fn blocks(e: &Engine, url: &str, source: &str, kind: i32) -> bool {
    check(e, url, source, kind) & BLOCK != 0
}

/// A bundled list, read from the generator's copy.
fn bundled(name: &str) -> String {
    std::fs::read_to_string(format!("{}/../../tools/filterlists/{name}.txt", env!("CARGO_MANIFEST_DIR"))).unwrap()
}

/// The rules of a list that start with `start`.
fn rules(list: &str, start: &str) -> String {
    let found: Vec<&str> = list.lines().filter(|l| l.starts_with(start)).collect();
    assert!(!found.is_empty(), "no rule starts with {start}");
    found.join("\n")
}

#[test]
fn a_lookahead_leaves_an_empty_group() {
    let ahead = |group, negative, body: &str| Check::Ahead { group, negative, body: body.to_string() };
    let of = |source: &str| skeleton(source).map(|s| (s.regex, s.checks));
    assert_eq!(of(r"^a\/(?!b|c)[a-z(]+$"), Some((r"^a\/()[a-z(]+$".into(), vec![ahead(1, true, "b|c")])));
    assert_eq!(
        of(r"^(a)(?=(b)\d)(?=[)]c)d"),
        Some((r"^(a)()()d".into(), vec![ahead(2, false, r"(b)\d"), ahead(3, false, "[)]c")]))
    );
    assert_eq!(
        of(r"^([a-z]{3})\.(?:x|\1)$"),
        Some((r"^([a-z]{3})\.(?:x|([a-z]{3}))$".into(), vec![Check::Same { group: 2, original: 1 }]))
    );
    assert_eq!(
        of(r"(?!(q))(w)\2"),
        Some((r"()(w)(w)".into(), vec![ahead(1, true, "(q)"), Check::Same { group: 3, original: 2 }])),
        "a group inside a lookahead counts for the numbers of the original"
    );
}

#[test]
fn regexes_we_cannot_check_stay_as_they_are() {
    for source in [
        "plain[a-z]+", r"\(?=x", "[(?=]x", // no lookahead at all
        "(?<=a)b", "(?<!a)b", "(?<n>a)b", "(?:a(?=b))+", "(?:a(?!b)){2}", "(a(?=b))*c", "(?=a(?=b))", "(?=^a)", r"(?=a\b)",
        r"(?=(a))\1", r"\1(a)", r"(a)\1+", r"(a)\10", r"((a)b)\1", "(?=a)*b", "(?=a", "(?=a)[", "(?=a)[[]", "(?=[a--b])", r"(?=a)\",
    ] {
        assert_eq!(skeleton(source), None, "{source}");
    }
    let e = engine("/^https:\\/\\/a\\.example\\/(?<=\\/)x/$script\n/a\\.example\\/(?:x(?=y))+/$script");
    assert!(!blocks(&e, "https://a.example/xy", PAGE, SCRIPT));
}

#[test]
fn the_russian_catch_all_blocks_everything_but_its_words() {
    let e = engine(&rules(&bundled("ru-adlist"), "/^(?!.*(24liveblog.com|"));
    let page = "https://www.7days.ru/news/";
    for kind in [SCRIPT, XHR, 4] {
        assert!(blocks(&e, "https://ads.example/x", page, kind), "{kind}");
    }
    for allowed in [
        "https://cdn.example/player/v2/app.js", "https://code.jquery.com/jquery-3.7.1.min.js", "https://yastatic.net/s3/x.js",
        "https://cdn.example/PLAYER.js",
    ] {
        assert!(!blocks(&e, allowed, page, SCRIPT), "{allowed}");
    }
    assert!(!blocks(&e, "https://ads.example/x.png", page, IMAGE), "images are not among its types");
    assert!(!blocks(&e, "https://static.7days.ru/x.js", page, SCRIPT), "third-party only");
    assert!(!blocks(&e, "https://ads.example/x.js", PAGE, SCRIPT), "other sites are not touched");
}

#[test]
fn ublock_catch_alls_match_as_in_ublock() {
    let e = engine(&rules(&bundled("ubo-filters"), r"/^https?:\/\/[a-z]{8,15}\.top\/(?!api|available|team)"));
    assert!(blocks(&e, "https://abcdefghij.top/config.json", PAGE, XHR));
    for url in ["https://abcdefghij.top/apiv.json", "https://abcdefghij.top/teams.json", "https://abcdefghij.top/Config.json"] {
        assert!(!blocks(&e, url, PAGE, XHR), "{url}");
    }
    assert!(!blocks(&e, "https://abcdefghij.top/config.json", PAGE, SCRIPT));

    let e = engine(&rules(&bundled("ubo-filters"), r"/^https?:\/\/[0-9a-z]{4,8}\.fun\/(?=[a-z]*[0-9A-Z])"));
    assert!(blocks(&e, "https://a1b2c3.fun/xYz12.js", PAGE, SCRIPT));
    assert!(!blocks(&e, "https://a1b2c3.fun/jquery.js", PAGE, SCRIPT), "a lower-case name is no random one");

    // Two lookaheads at one place and `to=com`, which the crate alone discards.
    let e = engine(&rules(&bundled("ubo-filters"), r"/^https?:\/\/[a-z]{7,}\.com\/(?=[\/a-zA-Z]*[+0-9])(?=[+\/0-9a-z]*[A-Z])[+\/0-9a-zA-Z]{140"));
    let (lower, mixed) = ("a1".repeat(80), "aB1".repeat(60));
    assert!(blocks(&e, &format!("https://abcdefgh.com/{mixed}"), PAGE, IMAGE));
    assert!(!blocks(&e, &format!("https://abcdefgh.com/{lower}"), PAGE, IMAGE));
    assert!(!blocks(&e, &format!("https://abcdefgh.com/{mixed}"), "https://www.mit.edu/", IMAGE), "from=~edu");
    assert!(!blocks(&e, &format!("https://abcdefgh.net/{mixed}"), PAGE, IMAGE));
}

#[test]
fn frames_and_popups_of_one_rule() {
    let rule = rules(&bundled("ubo-filters"), r"/^https?:\/\/(?:[a-z]{2}\.)?[0-9a-z]{7,16}\.com\/[a-z](?=[a-z]{0,25}[0-9A-Z])");
    assert!(rule.contains("$frame,xhr,popup,"));
    let (random, plain) = ("https://ab.abcdef123.com/xAbCd12/123456?a=1", "https://ab.abcdef123.com/article/123456?a=1");
    let e = engine(&rule);
    assert!(blocks(&e, random, PAGE, FRAME) && blocks(&e, random, PAGE, XHR));
    assert!(!blocks(&e, plain, PAGE, FRAME) && !blocks(&e, random, PAGE, DOC));
    // What `PopupRules` makes of the rule for the popup engine.
    let e = engine(&rule.replace("$frame,xhr,popup,", "$document,"));
    assert!(blocks(&e, random, PAGE, DOC) && !blocks(&e, plain, PAGE, DOC));
}

#[test]
fn a_backreference_wants_the_same_text() {
    let e = engine(&rules(&bundled("ubo-badware"), r"/^https:\/\/[0-9a-z]{7}\.([0-9a-z]{7})\.top\/"));
    let page = |url: &str| blocks(&e, url, url, DOC);
    assert!(page("https://abcdefg.x1y2z3a.top/qwertyu?t=x1y2z3a&cid=77"));
    assert!(!page("https://abcdefg.x1y2z3a.top/qwertyu?t=x1y2z3b&cid=77"));
    let e = engine(r"/^https:\/\/as\.([a-z]+\.[a-z]+)\/(?:loader|s\/(?:www\.)?\1)\.js$/$script,1p");
    for (url, blocked) in [("s/site.com", true), ("s/www.site.com", true), ("loader", true), ("s/else.com", false), ("S/SITE.com", true)] {
        assert_eq!(blocks(&e, &format!("https://as.site.com/{url}.js"), "https://site.com/", SCRIPT), blocked, "{url}");
    }
}

#[test]
fn exceptions_important_and_badfilter_work_as_for_any_rule() {
    let rule = r"/^https:\/\/[a-z]+\.example\/(?!good)[a-z]+\.js$/$script";
    let (bad, good) = ("https://ads.example/bad.js", "https://ads.example/good.js");
    let e = engine(rule);
    assert!(blocks(&e, bad, PAGE, SCRIPT) && !blocks(&e, good, PAGE, SCRIPT));
    for exception in ["@@||ads.example^", "@@*$script,domain=page.example", "@@||page.example^$document\n@@||ads.example^$script"] {
        let e = from_lists(vec![rule.to_string(), exception.to_string()], &[]).unwrap();
        assert_eq!(check(&e, bad, PAGE, SCRIPT) & (BLOCK | EXCEPTION), EXCEPTION, "{exception}");
    }
    assert!(blocks(&engine(&format!("{rule},important\n@@||ads.example^")), bad, PAGE, SCRIPT));
    assert!(!blocks(&engine(&format!("{rule}\n{rule},badfilter")), bad, PAGE, SCRIPT));
    let e = engine("||ads.example^\n@@/^https:\\/\\/ads\\.example\\/(?!bad)/$script");
    assert!(blocks(&e, bad, PAGE, SCRIPT), "an exception that does not hold excepts nothing");
    assert_eq!(check(&e, good, PAGE, SCRIPT) & (BLOCK | EXCEPTION), EXCEPTION);
    let e = engine(&format!("{rule}\n||ads.example/good.js"));
    assert!(blocks(&e, good, PAGE, SCRIPT), "another rule still blocks what this one leaves");
}

#[test]
fn a_redirect_rule_with_a_lookahead_redirects_only_its_matches() {
    let mut e = engine(r"/^https:\/\/[a-z]+\.example\/(?!good)[a-z]+\.js$/$script,redirect=noop.js,important,domain=japscan.*");
    let resources = r#"[{"name":"noop.js","aliases":[],"kind":{"mime":"application/javascript"},"content":"KGZ1bmN0aW9uKCkge30pKCk7"}]"#;
    assert!(load_resources(&mut e, resources));
    let page = "https://www.japscan.lol/";
    assert!(redirect(&e, "https://ads.example/bad.js", page, SCRIPT).is_some_and(|r| r.starts_with("data:")));
    assert_eq!(redirect(&e, "https://ads.example/good.js", page, SCRIPT), None);
    assert_eq!(check(&e, "https://ads.example/good.js", page, SCRIPT), 0);
}

#[test]
fn a_match_may_start_at_a_later_place() {
    let e = engine(r"/\/img\/(?!new).+\.gif/$image,1p,domain=site.org");
    let gif = |path: &str| blocks(&e, &format!("https://site.org{path}"), "https://site.org/", IMAGE);
    assert!(gif("/img/old.gif") && !gif("/img/new.gif"));
    assert!(gif("/img/new/img/old.gif"), "the second /img/ fits");
}

#[test]
fn lookaheads_survive_serialization() {
    let rule = r"/^https:\/\/[a-z]+\.com\/(?!good)[a-z]+\.js$/$script,3p,to=com";
    let e = from_serialized(&engine(rule).serialize()).expect("engine");
    assert!(blocks(&e, "https://ads.com/bad.js", PAGE, SCRIPT) && !blocks(&e, "https://ads.com/good.js", PAGE, SCRIPT));
}

/// Every rule of the bundled lists that needs help gets it, or is one the crate drops for an option.
#[test]
fn all_bundled_lookaround_rules_are_covered() {
    let needs_help = regex::Regex::new(r"\(\?[=!<]|\\[1-9]").unwrap();
    let (mut covered, mut dropped) = (0, Vec::new());
    for entry in std::fs::read_dir(concat!(env!("CARGO_MANIFEST_DIR"), "/../../tools/filterlists")).unwrap() {
        let path = entry.unwrap().path();
        if path.extension().is_none_or(|e| e != "txt") {
            continue;
        }
        for line in std::fs::read_to_string(&path).unwrap().lines().filter(|l| l.starts_with('/') || l.starts_with("@@/")) {
            let Some((pattern, options)) = line.rsplit_once('$').filter(|(p, _)| p.ends_with('/') && needs_help.is_match(p)) else {
                continue;
            };
            let source = pattern.trim_start_matches("@@").trim_matches('/');
            assert!(skeleton(source).is_some(), "{pattern}");
            if engine(line).lookarounds() == 1 { covered += 1 } else { dropped.push(options.to_string()) }
        }
    }
    println!("covered {covered}, dropped {dropped:#?}");
    assert!(covered >= 44);
    // Popup rules run in the popup engine; the engine knows no response headers.
    assert!(dropped.iter().all(|o| o.starts_with("popup,") || o.contains("header=")), "{dropped:?}");
}
