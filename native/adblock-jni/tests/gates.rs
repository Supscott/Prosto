//! The index for regex rules by the host they can match (`src/gates.rs`).
use adblock_jni::core::*;
use adblock_jni::gates::host_part;

const SCRIPT: i32 = 5;
const PAGE: &str = "https://page.example/";

fn engine(rules: &str) -> Engine {
    from_lists(vec![rules.to_string()], &[]).expect("engine")
}

fn blocks(e: &Engine, url: &str) -> bool {
    check(e, url, PAGE, SCRIPT) & BLOCK != 0
}

#[test]
fn the_host_part_ends_at_the_first_slash() {
    for (regex, host) in [
        (r"^https?:\/\/[a-z]{8,15}\.top\/x$", r"[a-z]{8,15}\.top"),
        (r"^https:\/\/(?:[0-9a-z]+\.){1,2}cfd\/[a-z]", r"(?:[0-9a-z]+\.){1,2}cfd"),
        (r"^http://a\.b/x|y/", ""), // an alternative without the host
        (r"^https?://[^/]+\.ru/x", r"[^/]+\.ru"),
        (r"^https?:\/\/[^\/.]+\.ru(?:\/a|\/b)\/x", ""), // a slash inside a group
        (r"^https?:\/\/a(?:b|c)\.ru\/(?:x|y)", r"a(?:b|c)\.ru"),
        (r"^https?:\/\/a\.ru\/?x", ""),
        (r"^https?:\/\/a.ru\/", ""),
        (r"^https?:\/\/[^.]+\.ru\/", ""),
        (r"^https?:\/\/[+-9]+\.ru\/", ""),
        (r"^https?:\/\/[-0-9a-z]+\.ru\/", r"[-0-9a-z]+\.ru"),
        (r"^https?:\/\/\W+\/", ""),
        (r"^https?:\/\/[^\/\W]+\/", ""),
        (r"^https?:\/\/a\.ru\b\/", ""),
        (r"^https?:\/\/a\.ru", ""),
        (r"https?:\/\/a\.ru\/", ""),
        (r"^https?:\/\/\/x", ""),
    ] {
        assert_eq!(host_part(regex).unwrap_or(""), host, "{regex}");
    }
}

#[test]
fn a_gated_rule_blocks_what_it_did() {
    let e = engine(concat!(
        r"/^https?:\/\/[a-z]{4,6}\.top\/x\d\.js$/$script,3p", "\n",
        r"/^https?:\/\/[a-z]{4,6}\.top\/y\d\.js$/$script,3p,to=good.top|~sub.good.top", "\n",
        r"/^https?:\/\/[a-z.]+:8080\/z\.js$/$script", "\n",
        r"@@/^https?:\/\/[a-z]{4,6}\.top\/x7\.js$/$script",
    ));
    for (url, blocked) in [
        ("https://abcd.top/x1.js", true), ("http://abcd.top/x2.js", true), ("https://abc.top/x1.js", false),
        ("https://abcd.top/x7.js", false), ("https://abcd.com/x1.js", false), ("https://abcd.top:81/x1.js", false),
        ("https://good.top/y1.js", true), ("https://abcd.top/y1.js", false), ("https://sub.good.top/y1.js", false),
        ("https://a.b.c:8080/z.js", true), ("https://a.b.c/z.js", false), ("https://a.b.c:8080", false),
    ] {
        // The second time the answer for the host comes from the cache.
        assert_eq!([blocks(&e, url), blocks(&e, url)], [blocked; 2], "{url}");
    }
    assert_eq!(check(&e, "https://abcd.top/x1.js", "https://abcd.top/", SCRIPT), 0, "3p");
    assert_eq!(check(&e, "https://abcd.top/x1.js", PAGE, 3), 0, "script only");
}

#[test]
fn rules_that_share_a_host_pattern_keep_their_own_types() {
    let e = engine("/^https:\\/\\/a[0-9]\\.top\\/x/$image,3p\n/^https:\\/\\/a[0-9]\\.top\\/y/$script\n/^https:\\/\\/a[0-9]\\.top\\/y1/$script,badfilter");
    assert!(blocks(&e, "https://a1.top/y") && !blocks(&e, "https://a1.top/x"));
    assert_eq!(check(&e, "https://a1.top/x", PAGE, 3) & BLOCK, BLOCK);
    let e = engine("/^https:\\/\\/a[0-9]\\.top\\/y/$script\n/^https:\\/\\/a[0-9]\\.top\\/y/$script,badfilter");
    assert!(!blocks(&e, "https://a1.top/y"));
}

#[test]
fn one_unreadable_host_pattern_does_not_close_the_others() {
    let e = engine("/^https:\\/\\/a[z-b]\\.top\\/x/$script\n/^https:\\/\\/a[0-9]\\.top\\/x/$script");
    assert!(blocks(&e, "https://a1.top/x"));
}

/// Every plain regex rule of the bundled lists, once with its gate and once written so that it gets
/// none, on addresses made for all of them: the answers must be the same.
#[test]
fn gates_change_no_answer_of_the_bundled_rules() {
    let hosts = [
        "abcdefgh.com", "ab.abcdefgh.com", "a1b2c3.fun", "abcdefghij.top", "www1.abcdef.info", "abcdefgh.website", "x1y2z3a.com",
        "a.abcdef.net", "dl.a1b2c3.com", "cdn.jsdelivr.net", "abcdefgh.cloudfront.net", "abcdefghij.xyz", "ab12cd34ef.co", "a-b.example.org",
    ];
    let paths = ["", "tag.min.js", "vignette.min.js", "xAb12.js", "aBcD12eF/123456", "aBcDeF123456/abcde?param_1=2", "js?t=ab&ns=cd", "x.json"];
    let mut compared = 0;
    for entry in std::fs::read_dir(concat!(env!("CARGO_MANIFEST_DIR"), "/../../tools/filterlists")).unwrap() {
        let path = entry.unwrap().path();
        if path.extension().is_none_or(|e| e != "txt") {
            continue;
        }
        let list = std::fs::read_to_string(&path).unwrap();
        let gated: Vec<&str> = list
            .lines()
            .filter(|l| l.starts_with("/^http") && !l.contains("(?=") && !l.contains("(?!") && !l.contains("to="))
            .filter(|l| l.rsplit_once('$').is_some_and(|(p, _)| p.ends_with('/')))
            .collect();
        let bare: Vec<String> = gated.iter().map(|l| l.replacen("/^http", "/^(?:)http", 1)).collect();
        let (with, without) = (engine(&gated.join("\n")), engine(&bare.join("\n")));
        for host in hosts {
            for path in paths {
                for kind in [1, 2, 3, SCRIPT, 8] {
                    let url = format!("https://{host}/{path}");
                    assert_eq!(check(&with, &url, PAGE, kind), check(&without, &url, PAGE, kind), "{url} {kind}");
                    compared += 1;
                }
            }
        }
    }
    assert!(compared > 1000);
}
