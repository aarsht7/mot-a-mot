"""Validate the public word contract before a build or content update."""
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[1]
raw = (ROOT / 'content/deck.json').read_bytes()
assert len(raw) <= 2 * 1024 * 1024, 'Deck exceeds Android download limit'
deck = json.loads(raw)
assert deck['schemaVersion'] == 1 and isinstance(deck['version'], int) and deck['version'] > 0
assert deck['language'] == 'fr-FR'
assert 0 < len(deck['words']) <= 5000
ids = set()
tenses = {'Présent', 'Passé composé', 'Imparfait', 'Futur simple', 'Conditionnel', 'Subjonctif'}
for word in deck['words']:
    assert re.fullmatch(r'[a-z0-9-]{1,80}', word['id']), word['id']
    assert word['id'] not in ids, f"Duplicate {word['id']}"
    ids.add(word['id'])
    for key in ['french', 'english', 'topic', 'example', 'exampleEnglish']:
        assert isinstance(word[key], str) and word[key].strip() and len(word[key]) <= 500, (word['id'], key)
    assert word['kind'] in {'noun', 'verb', 'adjective', 'adverb', 'phrase'}
    assert word.get('level') in {'A1', 'A2', 'B1', 'B2', 'C1', 'C2'}, (word['id'], 'level')
    assert isinstance(word.get('informal', False), bool), (word['id'], 'informal')
    assert len(word.get('note', '')) <= 1000
    assert word.get('gender') in {'m', 'f', 'm/f'} if word['kind'] == 'noun' else word.get('gender') is None
    conjugations = word.get('conjugations', {})
    assert not conjugations or word['kind'] == 'verb'
    if word['kind'] == 'verb':
        assert set(conjugations) == tenses, word['id']
    for tense, forms in conjugations.items():
        assert tense in tenses and len(forms) == 6
        assert all(isinstance(form, str) and form.strip() and len(form) <= 160 for form in forms)
print(f"Validated {len(ids)} words, {sum(w['kind'] == 'verb' for w in deck['words'])} verbs, deck v{deck['version']}")
