//! Options that adblock-rust takes in another way than uBlock Origin, with the rules of the bundled lists.
use adblock_jni::core::*;
use adblock_jni::rewrite::{rule, split, Verdict};

const DOC: i32 = 1;
const FRAME: i32 = 2;
const IMAGE: i32 = 3;
const SCRIPT: i32 = 5;
const XHR: i32 = 8;
const PING: i32 = 10;

fn engine(rules: &str) -> Engine {
    let mut engine = from_lists(vec![rules.to_string()], &[]).expect("engine");
    assert!(load_resources(&mut engine, include_str!("../../../app/src/main/assets/adblock/resources.json")));
    engine
}

/// The lines of a bundled list, from the generator's copy, that have `part` in them.
fn bundled(name: &str, part: &str) -> String {
    let path = format!("{}/../../tools/filterlists/{name}.txt", env!("CARGO_MANIFEST_DIR"));
    let text = std::fs::read_to_string(path).unwrap();
    let found: Vec<&str> = text.lines().filter(|line| line.contains(part) && !line.starts_with('!')).collect();
    assert!(!found.is_empty(), "{name} has no rule with {part}");
    found.join("\n")
}

fn blocks(e: &Engine, url: &str, source: &str, kind: i32) -> bool {
    check(e, url, source, kind) & (BLOCK | EXCEPTION) == BLOCK
}

fn text(line: &str) -> String {
    match rule(line) {
        Verdict::Replace(new) => new.text,
        other => panic!("{line}: {other:?}"),
    }
}

#[test]
fn an_important_redirect_rule_does_not_block() {
    let rules = bundled("ubo-filters", "redirect-rule=noop.js,domain=th.gl,important");
    let page = "https://www.th.gl/";
    let e = engine(&rules);
    assert_eq!(check(&e, "https://cdn.example/app.js", page, SCRIPT) & (BLOCK | IMPORTANT), 0);

    let e = engine(&format!("{rules}\n||ads.example^\n*$script,redirect-rule=googletagservices_gpt.js:50,domain=th.gl"));
    assert_eq!(check(&e, "https://cdn.example/app.js", page, SCRIPT) & BLOCK, 0);
    assert!(blocks(&e, "https://ads.example/ad.js", page, SCRIPT));
    let noop = redirect(&engine("||a.example^$script,redirect=noop.js"), "https://a.example/x.js", page, SCRIPT);
    assert!(noop.is_some());
    assert_eq!(redirect(&e, "https://ads.example/ad.js", page, SCRIPT), noop, "important goes before a priority");

    let e = engine(&format!("{rules}\n||ads.example^\n@@||ads.example^$domain=th.gl"));
    assert!(!blocks(&e, "https://ads.example/ad.js", page, SCRIPT), "an exception still wins");
}

#[test]
fn an_important_redirect_rule_becomes_the_first_choice() {
    assert_eq!(text("||a.com^$script,redirect-rule=noop.js,1p,important"), "||a.com^$script,redirect-rule=noop.js:1000000,1p");
    assert_eq!(text("||a.com^$important,redirect-rule=noop.js:5"), "||a.com^$redirect-rule=noop.js:1000005");
    assert_eq!(rule("||a.com^$redirect-rule=noop.js:5"), Verdict::Keep);
    assert_eq!(rule("||a.com^$redirect=noop.js,important"), Verdict::Keep, "this one does block");
}

#[test]
fn an_exception_for_generic_hiding_and_requests_does_both() {
    for (list, part, page, kinds, other) in [
        ("ubo-quick-fixes", "$ghide,xhr,domain=", "https://veev.to/", &[XHR][..], SCRIPT),
        ("ubo-quick-fixes", "$ghide,xhr,domain=", "https://doods.to/", &[XHR], SCRIPT),
        ("ubo-filters", "$script,xhr,ghide,domain=uptoplay.net", "https://uptoplay.net/", &[SCRIPT, XHR], IMAGE),
    ] {
        let e = engine(&format!("{}\n||ads.example^\n##.ad", bundled(list, part)));
        for kind in kinds {
            assert!(!blocks(&e, "https://ads.example/x", page, *kind), "{page} {kind}");
            assert!(blocks(&e, "https://ads.example/x", "https://else.example/", *kind));
        }
        assert!(blocks(&e, "https://ads.example/x", page, other), "only the named types are let through");
        assert!(cosmetic_json(&e, page).contains("\"generichide\":true"), "{page}");
        assert!(cosmetic_json(&e, "https://else.example/").contains("\"generichide\":false"));
    }
    let e = engine("@@||im9.eu^$image,ghide,1p\n||im9.eu/ads^");
    assert!(!blocks(&e, "https://im9.eu/ads/1.png", "https://im9.eu/", IMAGE));
    assert!(blocks(&e, "https://im9.eu/ads/1.png", "https://else.example/", IMAGE), "1p limits it");
    assert!(cosmetic_json(&e, "https://im9.eu/a").contains("\"generichide\":true"));
}

#[test]
fn only_an_exception_with_ghide_and_a_type_is_split() {
    assert_eq!(split("@@*$ghide,xhr,domain=a.to"), ["@@*$ghide,domain=a.to", "@@*$xhr,domain=a.to"]);
    assert_eq!(split("@@||a.eu^$image,script,generichide,1p"), ["@@||a.eu^$generichide,1p", "@@||a.eu^$image,script,1p"]);
    for line in ["@@*$ghide,domain=a.to", "@@||a.eu^$image,1p", "||a.eu^$image", "a.eu##.x", ""] {
        assert_eq!(split(line), [line]);
    }
    // Each half goes through the other rewrites.
    let e = engine("@@*$ghide,xhr,domain=site.*\n||ads.example^\n##.ad");
    assert!(!blocks(&e, "https://ads.example/x", "https://site.co.uk/", XHR));
    assert!(cosmetic_json(&e, "https://site.co.uk/").contains("\"generichide\":true"));
}

#[test]
fn a_rule_for_everything_but_the_document_matches() {
    let e = engine(&bundled("ubo-quick-fixes", "||pahe.plus^$~doc"));
    for kind in [FRAME, IMAGE, SCRIPT, XHR, PING] {
        assert!(blocks(&e, "https://pahe.plus/x", "https://else.example/", kind), "{kind}");
    }
    assert!(!blocks(&e, "https://pahe.plus/", "https://pahe.plus/", DOC), "the page itself opens");

    let e = engine(&bundled("ubo-quick-fixes", "||intercelestial.com^$~doc,~beacon"));
    assert!(blocks(&e, "https://intercelestial.com/x", "https://else.example/", SCRIPT));
    assert!(!blocks(&e, "https://intercelestial.com/x", "https://else.example/", PING));
    assert!(!blocks(&e, "https://intercelestial.com/", "https://intercelestial.com/", DOC));

    let e = engine(&bundled("easyprivacy", "/webtracking/*$~document"));
    assert!(blocks(&e, "https://a.example/webtracking/1", "https://a.example/", XHR));
    assert!(!blocks(&e, "https://a.example/webtracking/1", "https://a.example/", FRAME));
    assert!(!blocks(&e, "https://a.example/webtracking/1", "https://a.example/webtracking/1", DOC));
    assert!(!blocks(&e, "https://a.example/webtracking/1", "https://wwwapps.ups.com/", XHR));
}

#[test]
fn a_negated_document_never_widens_a_rule() {
    assert_eq!(text("||a.com^$script,~doc"), "||a.com^$script");
    assert_eq!(text("||a.com^$~document,~ping"), "||a.com^$~ping");
    assert_eq!(rule("||a.com^$all,~doc"), Verdict::Drop);
}

#[test]
fn a_rule_with_a_method_matches_only_that_method() {
    let url = "https://www.perplexity.ai/rest/metrics/collect";
    let page = "https://www.perplexity.ai/";
    let e = engine(&bundled("ubo-privacy", "perplexity.ai/rest/metrics/collect"));
    assert!(blocks(&e, url, page, XHR | POST));
    assert!(!blocks(&e, url, page, XHR));
    assert!(!blocks(&e, url, page, XHR | HEAD));

    let e = engine("||a.example^$xhr,method=get\n||b.example^$xhr,method=head|post\n||c.example^\n@@||c.example^$xhr,method=head");
    let answers = |url: &str| [0, POST, HEAD, POST | HEAD].map(|method| blocks(&e, url, page, XHR | method));
    assert_eq!(answers("https://a.example/"), [true, false, false, true], "both bits together are a GET");
    assert_eq!(answers("https://b.example/"), [false, true, true, false]);
    assert_eq!(answers("https://c.example/"), [true, true, false, true]);
    let reported = check(&e, "https://c.example/", page, XHR | HEAD | REPORT_EXCEPTIONS);
    assert_eq!(reported & EXCEPTION, EXCEPTION, "the bits combine");
    assert_eq!(check(&e, "https://c.example/", page, 0x800 | XHR), 0, "an unknown bit is no request");
}

#[test]
fn a_redirect_follows_the_method() {
    let e = engine("||a.example^\n*$xhr,redirect-rule=nooptext,method=head");
    assert!(redirect(&e, "https://a.example/", "https://p.example/", XHR | HEAD).is_some());
    assert!(redirect(&e, "https://a.example/", "https://p.example/", XHR).is_none());
}
