//! The option rewriting of `src/rewrite.rs`: the text it produces and what the engine then does.
use adblock_jni::core::*;
use adblock_jni::engine::Notes;
use adblock_jni::rewrite::{rule, Verdict};

const DOC: i32 = 1;
const SCRIPT: i32 = 5;

fn engine(rules: &str) -> Engine {
    from_lists(vec![rules.to_string()], &[]).expect("engine")
}

fn list(text: String) -> String {
    adblock_jni::rewrite::list(text, &mut Notes::default())
}

/// BLOCK / EXCEPTION bits of a script request.
fn script(e: &Engine, url: &str, source: &str) -> i32 {
    check(e, url, source, SCRIPT) & (BLOCK | EXCEPTION)
}

fn becomes(from: &str, to: &str) {
    match rule(from) {
        Verdict::Replace(new) => assert_eq!(new.text, to, "{from}"),
        other => panic!("{from}: {other:?}"),
    }
}

#[test]
fn denyallow_blocks_everything_but_the_listed_hosts() {
    let e = engine("*$script,3p,denyallow=google.com|JQuery.com,domain=popup.site|other.site");
    let from = "https://www.popup.site/";
    assert_eq!(script(&e, "https://ads.example/x.js", from), BLOCK);
    assert_eq!(script(&e, "https://google.com/x.js", from), 0);
    assert_eq!(script(&e, "https://apis.google.com/x.js", from), 0, "subdomains are excluded too");
    assert_eq!(script(&e, "https://code.jquery.com/x.js", from), 0, "host names compare in lower case");
    assert_eq!(script(&e, "https://notgoogle.com/x.js", from), BLOCK);
    assert_eq!(script(&e, "https://cdn.popup.site/x.js", from), 0, "3p still limits the rule");
    assert_eq!(script(&e, "https://ads.example/x.js", "https://clean.site/"), 0, "domain= still limits it");
}

#[test]
fn denyallow_works_in_exceptions_and_badfilter() {
    let e = engine("||ads.example^\n||keep.example^\n@@*$script,denyallow=ads.example,domain=site.org");
    assert_eq!(script(&e, "https://ads.example/x.js", "https://site.org/"), BLOCK);
    assert_eq!(script(&e, "https://keep.example/x.js", "https://site.org/"), EXCEPTION);
    let e = engine("*$script,denyallow=a.com,domain=site.org\n*$script,denyallow=a.com,domain=site.org,badfilter");
    assert_eq!(script(&e, "https://ads.example/x.js", "https://site.org/"), 0);
}

#[test]
fn denyallow_joins_an_existing_to() {
    becomes("*$denyallow=x.com|y.com,to=com|~z.com,domain=a.org", "*$domain=a.org,to=~x.com|~y.com|~z.com|com");
    let e = engine("/ad.js$script,to=cdn.example|~old.cdn.example,denyallow=ok.cdn.example");
    assert_eq!(script(&e, "https://cdn.example/ad.js", "https://s.org/"), BLOCK);
    assert_eq!(script(&e, "https://ok.cdn.example/ad.js", "https://s.org/"), 0);
    assert_eq!(script(&e, "https://old.cdn.example/ad.js", "https://s.org/"), 0);
    assert_eq!(script(&e, "https://else.example/ad.js", "https://s.org/"), 0);
}

#[test]
fn to_option_is_honoured() {
    let e = engine("/ad.js$script,to=cdn.example\n@@/ad.js$script,to=good.cdn.example");
    assert_eq!(script(&e, "https://a.cdn.example/ad.js", "https://s.org/"), BLOCK);
    assert_eq!(script(&e, "https://good.cdn.example/ad.js", "https://s.org/"), EXCEPTION);
    assert_eq!(script(&e, "https://other.example/ad.js", "https://s.org/"), 0);
}

#[test]
fn a_to_of_public_suffixes_limits_a_rule_without_an_index_key() {
    let catch_all = r"/^https:\/\/[a-z]+\d\.[a-z.]+\/x\.js$/$script,3p";
    let (com, net, front) = ("https://ad1.com/x.js", "https://ad1.net/x.js", "https://ad1.cloudfront.net/x.js");
    for (to, blocked) in [("com", [1, 0, 0]), ("com|net", [1, 1, 1]), ("cloudfront.net", [0, 0, 1]), ("~com", [0, 1, 1]), ("com|ad1.net", [1, 1, 0])] {
        let e = engine(&format!("{catch_all},to={to}"));
        assert_eq!([com, net, front].map(|url| script(&e, url, "https://s.org/")), blocked, "{to}");
    }
    becomes("*$script,to=CO.UK|~a.co.uk|b.org", "*$script,to=~a.co.uk|co.uk.broad.invalid|b.org");
    becomes("*$script,3p,denyallow=a.com", "*$script,3p,to=~a.com|any.invalid");
    let e = engine("*$script,3p,denyallow=a.com");
    assert_eq!(script(&e, com, "https://s.org/"), BLOCK);
    assert_eq!(script(&e, "https://a.com/x.js", "https://s.org/"), 0);
    assert_eq!(script(&e, "https://cdn.s.org/x.js", "https://s.org/"), 0);
}

#[test]
fn popup_next_to_another_type_is_removed() {
    becomes("||a.example^$doc,popup", "||a.example^$doc");
    becomes("/x$popup,3p,script,domain=b.org", "/x$3p,script,domain=b.org");
    for line in ["||a.example^$popup", "||a.example^$popup,3p", "||a.example^$~popup,script", "||a.example^$popup,~script"] {
        assert_eq!(rule(line), Verdict::Keep, "{line}");
    }
    let e = engine("||a.example^$popup\n||b.example^$popup,script");
    assert_eq!(script(&e, "https://a.example/", "https://s.org/"), 0);
    assert_eq!(script(&e, "https://b.example/", "https://s.org/"), BLOCK);
    assert_eq!(check(&e, "https://b.example/", "https://b.example/", DOC), 0);
}

#[test]
fn strict_party_options_compare_the_hosts() {
    becomes("/x.js$script,1p,strict1p", "/x.js$script,1p,to=same-host.invalid");
    becomes("/x.js$strict1p,script", "/x.js$script,1p,to=same-host.invalid");
    becomes("/x.js$script,1p,strict3p", "/x.js$script,1p,to=other-host.invalid");
    becomes("/lib/x.js$script,strict3p", "/lib/x.js$script,to=~same-host.invalid");
    becomes("*$script,strict3p", "*$script,to=~same-host.invalid|any.invalid");
    becomes("/x.js$strict1p,to=a.com", "/x.js$1p,to=~other-host.invalid|a.com");
    becomes("/x.js$script,strict3p,to=a.com", "/x.js$script,to=~same-host.invalid|a.com");
    becomes("/x.js$script,strict1p,strict3p", "/x.js$script");
    let e = engine(
        "/own.js$script,1p,strict1p\n/far.js$script,strict3p\n/sub.js$script,1p,strict3p\n@@/own.js?ok$strict1p\n\
         /both.js$script,strict1p,strict3p",
    );
    let (own, sub, else_) = ("https://site.org", "https://cdn.site.org", "https://else.org");
    for (path, blocked) in [("own.js", [1, 0, 0]), ("far.js", [0, 1, 1]), ("sub.js", [0, 1, 0]), ("both.js", [1, 1, 1])] {
        let of = |host: &str| script(&e, &format!("{host}/{path}"), "https://site.org/");
        assert_eq!([own, sub, else_].map(of), blocked, "{path}");
    }
    assert_eq!(script(&e, "https://site.org/own.js?ok", "https://site.org/"), EXCEPTION);
}

#[test]
fn notes_are_removed() {
    becomes("||bad.example^$doc,reason=malicious", "||bad.example^$doc");
    becomes("||bad.example^$all,reason=\"Not the site, really\"", "||bad.example^$all, really\"");
    becomes("/x\\d+/$script,_____", "/x\\d+/$script");
    becomes("||bad.example^$reason=x", "||bad.example^");
    let e = engine("||bad.example^$doc,reason=see https://good.example\n||comma.example^$doc,reason=a, b");
    assert_eq!(check(&e, "https://bad.example/", "https://bad.example/", DOC) & BLOCK, BLOCK);
    assert_eq!(check(&e, "https://comma.example/", "https://comma.example/", DOC), 0, "no parser for commas in a note");
}

#[test]
fn rules_with_an_inexpressible_option_stay_dropped() {
    for option in [
        "ipaddress=1.2.3.4", "header=via:x", "urlskip=?u", "uritransform=/a/b/", "replace=/a/b/", "permissions=x=()",
        "cname", "top=a.com", "ehide", "shide", "inline-script", "somethingnew",
    ] {
        let e = engine(&format!(
            "/ad.js${option}\n/ad.js$script,1p,strict1p,{option}\n/ad.js$denyallow=a.com,domain=site.org,{option}\n\
             /ad.js$to=~a.com,reason=x,{option}"
        ));
        assert_eq!(script(&e, "https://site.org/ad.js", "https://site.org/"), 0, "{option}");
    }
}

#[test]
fn a_rule_is_dropped_when_an_exclusion_would_be_lost() {
    for options in [
        "script,denyallow=*.google.*,domain=a.org", "script,denyallow=/x/,domain=a.org", "script,denyallow=,domain=a.org",
        "script,denyallow,domain=a.org", "script,~denyallow=a.com", "script,to=~goo*.com", "script,to=com|~/x/",
        "script,to=/x/|~a.com", "script,to=~пример.рф", "script,~to=a.com", "script,to=a.com,to=b.com",
        "script,denyallow=a.com,domain=~foo.*.x", "script,1p,strict1p,domain=/x/|~a.com",
    ] {
        assert_eq!(rule(&format!("*${options}")), Verdict::Drop, "{options}");
    }
    // An inclusion the crate cannot match only narrows the rule.
    becomes("*$to=goo*.com|~google.dev,script", "*$script,to=~google.dev|goo*.com");
    let e = engine("*$to=goo*.com|~google.dev,script,domain=a.org");
    assert_eq!(script(&e, "https://ads.example/x.js", "https://a.org/"), 0);
}

#[test]
fn generic_hiding_exceptions_with_an_entity_become_a_question_for_the_engine() {
    becomes("@@*$ghide,domain=site.*|b.org", "||generichide.invalid^$document,important,domain=site.*|b.org");
    becomes("@@$from=site.*,generichide,badfilter", "||generichide.invalid^$from=site.*,document,important,badfilter");
    let text = "||a.example^\n@@*$ghide,domain=site.*\nb.org##.x\n".to_string();
    assert!(list(text).contains("\n||generichide.invalid^$document,important,domain=site.*\n"));
}

#[test]
fn other_lines_stay_as_they_are() {
    for line in [
        "! *$script,denyallow=a.com", "||ads.example^", "||ads.example^$script,3p", "", "[Adblock Plus 2.0]",
        "@@*$ghide,domain=a.org", "@@||a.org^$ghide,domain=site.*", "@@*$ghide,script,domain=site.*", "*$ghide,domain=site.*",
        "example.org##+js(set-local-storage-item, a$$_, $remove$)", "example.org##a[href$=x],to=y", "x.org#@#.a$_",
    ] {
        assert_eq!(rule(line), Verdict::Keep, "{line}");
    }
    let untouched = "! t\n||a.example^\nx.org##.ad".to_string();
    let address = untouched.as_ptr();
    let same = list(untouched);
    assert_eq!(same.as_ptr(), address, "an unchanged list is not copied");
    // The quick look at a line that `list` takes first must not miss what `rule` would change.
    for options in ["to=~a.b", "denyallow=a.b", "strict1p", "~strict1p", "strict3p", "~strict3p", "reason=x", "_", "___"] {
        for line in [format!("/a$/x${options}"), format!("/a${options}"), format!("/a$script,{options}"), format!("/a${options},script")] {
            let expected = match rule(&line) {
                Verdict::Replace(new) => format!("b^\n{}\nc^$script\n", new.text),
                other => panic!("{line}: {other:?}"),
            };
            assert_eq!(list(format!("b^\n{line}\nc^$script\n")), expected, "{line}");
        }
    }
    assert_eq!(list("a^\r\n  b$_  \nc$to=~d*\ne$reason=x".into()), "a^\r\nb\ne\n");
}

/// The crate leaves a rule out without a word when it finds no index key for it. It still stores the
/// hosts of its options, 8 bytes each.
#[test]
fn the_crate_indexes_every_rewritten_bundled_rule() {
    use adblock::lists::{parse_filter, FilterSet, ParseOptions};
    let size = |rule: &str| {
        let mut set = FilterSet::new(false);
        set.add_filter_list(rule.to_string(), ParseOptions::default());
        adblock::Engine::new_with_filter_set(set).serialize().len()
    };
    let hosts = |rule: &str| rule.rsplit_once('$').map_or(0, |(_, options)| options.matches(['|', '=']).count());
    let (empty, mut rewritten) = (size(""), 0);
    for entry in std::fs::read_dir(concat!(env!("CARGO_MANIFEST_DIR"), "/../../tools/filterlists")).unwrap() {
        let path = entry.unwrap().path();
        if path.extension().is_none_or(|e| e != "txt") {
            continue;
        }
        for line in std::fs::read_to_string(&path).unwrap().lines() {
            let Verdict::Replace(new) = rule(line.trim()) else { continue };
            let has = |option: &str| new.text.contains(option);
            if parse_filter(&new.text, false, ParseOptions::default()).is_err() || has("badfilter") || has("removeparam") {
                continue;
            }
            rewritten += 1;
            assert!(size(&new.text) >= empty + 40 + 8 * hosts(&new.text), "{line} -> {}", new.text);
        }
    }
    assert!(rewritten > 800, "{rewritten}");
}
