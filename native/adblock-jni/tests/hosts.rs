//! Entities (`site.*`, a site under any public suffix) in the options of network rules.
use adblock_jni::core::*;

const DOC: i32 = 1;
const SCRIPT: i32 = 5;
const AD: &str = "https://ads.example/x.js";

fn engine(rules: &str) -> Engine {
    from_lists(vec![rules.to_string()], &[]).expect("engine")
}

/// BLOCK / EXCEPTION bits of a script request.
fn script(e: &Engine, url: &str, source: &str) -> i32 {
    check(e, url, source, SCRIPT) & (BLOCK | EXCEPTION)
}

/// Pages of `site.*`, and pages that only look like it.
const SITE: [&str; 4] =
    ["https://site.com/", "https://site.co.uk/p?q", "https://www.site.de/", "http://a.b.site.com.br:8080/"];
const NOT_SITE: [&str; 6] = [
    "https://mysite.com/", "https://site.example.com/", "https://site-a.com/", "https://si.te/", "https://com/", "",
];

#[test]
fn an_entity_in_domain_covers_the_site_under_any_suffix() {
    for option in ["domain", "from"] {
        let e = engine(&format!("*$script,3p,{option}=site.*"));
        SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), BLOCK, "{page}"));
        NOT_SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), 0, "{page}"));
    }
    let e = engine("||ads.example^$domain=play.site.*|other.org");
    assert_eq!(script(&e, AD, "https://play.site.net/"), BLOCK, "an entity may name a subdomain");
    assert_eq!(script(&e, AD, "https://m.play.site.co.jp/"), BLOCK);
    assert_eq!(script(&e, AD, "https://site.net/"), 0);
    assert_eq!(script(&e, AD, "https://other.org/"), BLOCK, "plain hosts of the same option still count");
}

#[test]
fn an_excluded_entity_is_left_alone() {
    let e = engine("||ads.example^$script,domain=~site.*|~plain.org");
    SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), 0, "{page}"));
    NOT_SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), BLOCK, "{page}"));
    assert_eq!(script(&e, AD, "https://plain.org/"), 0);
    let e = engine("||ads.example^$script,domain=site.*|~site.fr");
    assert_eq!(script(&e, AD, "https://site.com/"), BLOCK);
    assert_eq!(script(&e, AD, "https://www.site.fr/"), 0, "the exclusion wins over the entity");
}

#[test]
fn entities_work_in_exceptions_important_rules_and_badfilter() {
    let e = engine("||ads.example^\n@@||ads.example^$script,domain=site.*");
    SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), EXCEPTION, "{page}"));
    NOT_SITE.iter().for_each(|page| assert_eq!(script(&e, AD, page), BLOCK, "{page}"));
    let e = engine("@@||ads.example^\n*$script,important,domain=site.*");
    assert_eq!(script(&e, AD, "https://site.com/"), BLOCK);
    assert_eq!(check(&e, AD, "https://else.com/", SCRIPT | REPORT_EXCEPTIONS) & (BLOCK | EXCEPTION), EXCEPTION);
    let e = engine("*$script,domain=site.*\n*$script,domain=site.*,badfilter");
    assert_eq!(script(&e, AD, "https://site.com/"), 0);
}

#[test]
fn an_entity_in_to_names_the_requested_host() {
    let e = engine("/x.js$script,to=cdn.*|~cdn.org\n||shop.$doc,to=shop.*|~shop.vn\n*$script,denyallow=google.*,domain=a.org");
    assert_eq!(script(&e, "https://cdn.co.uk/x.js", "https://s.org/"), BLOCK);
    assert_eq!(script(&e, "https://img.cdn.net/x.js", "https://s.org/"), BLOCK);
    assert_eq!(script(&e, "https://cdn.org/x.js", "https://s.org/"), 0);
    assert_eq!(script(&e, "https://mycdn.net/x.js", "https://s.org/"), 0);
    let page = |url: &str| check(&e, url, url, DOC) & BLOCK;
    assert_eq!(page("https://shop.top/"), BLOCK);
    assert_eq!(page("https://shop.vn/"), 0);
    assert_eq!(page("https://shop.bank.com/"), 0, "`||shop.` alone would block this one");
    assert_eq!(script(&e, "https://apis.google.co.uk/y.js", "https://a.org/"), 0);
    assert_eq!(script(&e, "https://ads.example/y.js", "https://a.org/"), BLOCK);
}

#[test]
fn entities_survive_serialization() {
    let e = from_serialized(&engine("*$script,domain=site.*").serialize()).expect("engine");
    assert_eq!(script(&e, AD, "https://www.site.co.uk/"), BLOCK);
    assert_eq!(script(&e, AD, "https://mysite.com/"), 0);
}

#[test]
fn a_page_of_an_entity_can_switch_generic_hiding_off() {
    let e = engine("@@*$ghide,domain=site.*|plain.org|~site.fr\n##[data-ad]\n##.ad\nsite.com,else.com##.own");
    let of = |page: &str| -> serde_json::Value { serde_json::from_str(&cosmetic_json(&e, page)).unwrap() };
    for page in ["https://www.site.com/", "https://site.co.uk/", "https://plain.org/"] {
        assert_eq!(of(page)["generichide"], true, "{page}");
    }
    assert_eq!(of("https://site.com/")["hide"], serde_json::json!([".own"]), "rules for the site stay");
    for page in ["https://else.com/", "https://site.fr/", "https://mysite.com/"] {
        assert_eq!(of(page)["generichide"], false, "{page}");
    }
    assert_eq!(of("https://else.com/")["hide"], serde_json::json!([".own", "[data-ad]"]));
    let e = engine("@@*$ghide,domain=site.*\n@@*$ghide,domain=site.*,badfilter\n##[data-ad]");
    assert!(cosmetic_json(&e, "https://site.com/").contains(r#""generichide":false"#));
}
