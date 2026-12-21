//! The option rewriting of `src/rewrite.rs`: the text it produces and what the engine then does.
use adblock_jni::core::*;
use adblock_jni::rewrite::{list, rule, Verdict};

const DOC: i32 = 1;
const SCRIPT: i32 = 5;

fn engine(rules: &str) -> Engine {
    from_lists(vec![rules.to_string()], &[]).expect("engine")
}

/// BLOCK / EXCEPTION bits of a script request.
fn script(e: &Engine, url: &str, source: &str) -> i32 {
    check(e, url, source, SCRIPT) & (BLOCK | EXCEPTION)
}

fn becomes(from: &str, to: &str) {
    assert_eq!(rule(from), Verdict::Replace(to.to_string()), "{from}");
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
    becomes("*$denyallow=x.com|y.com,to=com|~z.com,domain=a.org", "*$domain=a.org,to=~x.com|~y.com|com|~z.com");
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
fn strict_party_options() {
    becomes("/x.js$script,1p,strict1p", "/x.js$script,1p");
    becomes("/x.js$strict1p,script", "/x.js$script,1p");
    becomes("/x.js$script,3p,strict3p", "/x.js$script,3p");
    becomes("/x.js$script,strict3p", "/x.js$script,3p");
    becomes("/x.js$script,~strict1p", "/x.js$script,3p");
    becomes("/x.js$script,~3p,~strict3p", "/x.js$script,~3p");
    for contradiction in ["1p,strict3p", "~3p,strict3p", "3p,strict1p", "~first-party,strict1p", "strict1p,strict3p"] {
        assert_eq!(rule(&format!("/x.js$script,{contradiction}")), Verdict::Drop, "{contradiction}");
    }
    let e = engine("/own.js$script,1p,strict1p\n/far.js$script,strict3p\n/far.js$script,1p,strict3p\n@@/own.js?ok$strict1p");
    assert_eq!(script(&e, "https://site.org/own.js", "https://site.org/"), BLOCK);
    assert_eq!(script(&e, "https://site.org/own.js?ok", "https://site.org/"), EXCEPTION);
    assert_eq!(script(&e, "https://else.org/own.js", "https://site.org/"), 0);
    assert_eq!(script(&e, "https://else.org/far.js", "https://site.org/"), BLOCK);
    assert_eq!(script(&e, "https://cdn.site.org/far.js", "https://site.org/"), 0);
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
    becomes("*$to=goo*.com|~google.dev,script", "*$script,to=goo*.com|~google.dev");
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
                Verdict::Replace(new) => format!("b^\n{new}\nc^$script\n"),
                other => panic!("{line}: {other:?}"),
            };
            assert_eq!(list(format!("b^\n{line}\nc^$script\n")), expected, "{line}");
        }
    }
    assert_eq!(list("a^\r\n  b$_  \nc$to=~d*\ne$reason=x".into()), "a^\r\nb\ne\n");
}
