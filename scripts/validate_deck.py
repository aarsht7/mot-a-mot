"""Validate the public word contract before a build or content update."""
import json
import pathlib
import re
import unicodedata

ROOT = pathlib.Path(__file__).resolve().parents[1]
raw = (ROOT / 'content/deck.json').read_bytes()
assert len(raw) <= 2 * 1024 * 1024, 'Deck exceeds Android download limit'
deck = json.loads(raw)
assert deck['schemaVersion'] == 1 and isinstance(deck['version'], int) and deck['version'] > 0
assert deck['language'] == 'fr-FR'
assert 0 < len(deck['words']) <= 5000
ids = set()
fronts = {}
tenses = {'Présent', 'Passé composé', 'Imparfait', 'Futur simple', 'Conditionnel', 'Subjonctif'}
for word in deck['words']:
    assert re.fullmatch(r'[a-z0-9-]{1,80}', word['id']), word['id']
    assert word['id'] not in ids, f"Duplicate {word['id']}"
    ids.add(word['id'])
    for key in ['french', 'english', 'topic', 'example', 'exampleEnglish']:
        assert isinstance(word[key], str) and word[key].strip() and len(word[key]) <= 500, (word['id'], key)
    assert word['kind'] in {'noun', 'verb', 'adjective', 'adverb', 'phrase'}
    variants = word['french'].split(';') if word['kind'] == 'noun' else [word['french']]
    for variant in variants:
        front = unicodedata.normalize('NFKC', variant.strip()).casefold().replace('œ', 'oe').replace('’', "'")
        if word['kind'] == 'noun':
            front = re.sub(r"^(?:(?:un|une|le|la|les|des)\s+|l')", '', front)
        front = ''.join(c for c in front if c.isalnum())
        assert front not in fronts or fronts[front] == word['id'], f"Repeated French prompt: {word['id']} / {fronts.get(front)}"
        fronts[front] = word['id']
    assert word.get('level') in {'A1', 'A2', 'B1', 'B2', 'C1', 'C2'}, (word['id'], 'level')
    assert isinstance(word.get('informal', False), bool), (word['id'], 'informal')
    assert len(word.get('note', '')) <= 1000
    assert word.get('gender') in {'m', 'f', 'm/f'} if word['kind'] == 'noun' else word.get('gender') is None
    if word['kind'] == 'noun':
        if word['french'].startswith(('une ', 'la ')):
            assert word['gender'] in {'f', 'm/f'}, (word['id'], 'feminine article')
        if word['french'].startswith(('un ', 'le ')):
            assert word['gender'] in {'m', 'm/f'}, (word['id'], 'masculine article')
        if '; une ' in word['french']:
            assert word['gender'] == 'm/f', (word['id'], 'gendered pair')
    conjugations = word.get('conjugations', {})
    assert not conjugations or word['kind'] == 'verb'
    if word['kind'] == 'verb':
        assert set(conjugations) == tenses, word['id']
    for tense, forms in conjugations.items():
        assert tense in tenses and len(forms) == 6
        assert all(isinstance(form, str) and form.strip() and len(form) <= 160 for form in forms)
print(f"Validated {len(ids)} words, {sum(w['kind'] == 'verb' for w in deck['words'])} verbs, deck v{deck['version']}")
