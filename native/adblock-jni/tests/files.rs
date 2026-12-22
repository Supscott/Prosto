//! Engines built from list files (`from_list_files`): the same ones as from the texts of the lists.
use adblock_jni::core::*;
use std::path::PathBuf;

const SCRIPT: i32 = 5;
const STUBS: &str = include_str!("../../../tools/filterlists/scriptlet_stubs.json");

/// The files of `name` in the temporary folder of this test, one per list.
fn files(name: &str, lists: &[&[u8]]) -> Vec<String> {
    let dir = PathBuf::from(env!("CARGO_TARGET_TMPDIR")).join(name);
    std::fs::create_dir_all(&dir).unwrap();
    let write = |(i, list): (usize, &&[u8])| {
        let path = dir.join(format!("{i}.txt"));
        std::fs::write(&path, list).unwrap();
        path.to_str().unwrap().to_string()
    };
    lists.iter().enumerate().map(write).collect()
}

fn blocks(e: &Engine, url: &str) -> bool {
    check(e, url, "https://site.org/", SCRIPT) & BLOCK != 0
}

/// Every bundled list as the app ships it, with trust for uBlock's own: byte for byte the same engine.
#[test]
fn the_bundled_lists_give_the_same_engine_from_files_and_from_texts() {
    for engine in ["ads", "privacy"] {
        let dir = format!("{}/../../app/src/main/assets/filters/standard/{engine}", env!("CARGO_MANIFEST_DIR"));
        let mut paths: Vec<String> = std::fs::read_dir(dir).unwrap().map(|e| e.unwrap().path().to_str().unwrap().into()).collect();
        paths.sort();
        assert!(paths.len() > 2, "{paths:?}");
        let texts = paths.iter().map(|p| std::fs::read_to_string(p).unwrap()).collect();
        let trusted: Vec<bool> = paths.iter().map(|p| p.contains("/ubo-")).collect();
        let from_files = from_list_files(&paths, &trusted).expect("engine");
        assert!(from_files.serialize() == from_lists(texts, &trusted).expect("engine").serialize(), "{engine}");
    }
}

#[test]
fn malformed_utf_8_costs_only_the_rules_it_stands_in() {
    let paths = files("malformed", &[b"||a.example^\n||b\xff\xfe.example^\n||c.example^\n\xe2\x82", b"||d.example^\n"]);
    let e = from_list_files(&paths, &[]).expect("engine");
    for host in ["a", "c", "d"] {
        assert!(blocks(&e, &format!("https://{host}.example/x.js")), "{host}");
    }
    assert!(!blocks(&e, "https://b.example/x.js"));
}

#[test]
fn a_file_that_cannot_be_read_gives_no_engine() {
    let mut paths = files("missing", &[b"||a.example^\n"]);
    assert!(from_list_files(&paths, &[]).is_some());
    paths.push("/nonexistent-dir/list.txt".into());
    assert!(from_list_files(&paths, &[]).is_none());
}

#[test]
fn trust_goes_by_the_place_of_the_file() {
    let rule: &[u8] = b"example.org##+js(trusted-set-constant, a, 1)";
    let paths = files("trust", &[b"||a.example^", rule]);
    for (trusted, runs) in [(vec![false, true], true), (vec![true, false], false), (vec![], false)] {
        let mut e = from_list_files(&paths, &trusted).expect("engine");
        assert!(load_resources(&mut e, STUBS));
        assert_eq!(cosmetic_json(&e, "https://example.org/").contains("trusted-set-constant"), runs, "{trusted:?}");
    }
}
