# Practice levels

Mot à Mot offers A1, A2, B1, B2, C1, C2 and All levels. The preference is stored locally, included in backups and shared by Study, Words and the widget. No account or placement test is needed.

## What a label means

The Council of Europe's [CEFR global scale](https://www.coe.int/en/web/common-european-framework-reference-languages/table-1-cefr-3.3-common-reference-levels-global-scale) describes a person's communicative ability. Our labels are editorial estimates of vocabulary difficulty for a specific meaning and example. They are not a Council of Europe certified word list, a complete curriculum or a measurement of the learner's overall proficiency.

Use the following editorial guidance alongside the intended context, familiarity, frequency, register and example. A rare word is not automatically C2; an everyday word can have an advanced figurative use.

| Level | Label | Vocabulary focus |
| --- | --- | --- |
| A1 | Beginner | Basic needs, introductions and very familiar everyday objects and actions. |
| A2 | Elementary | Routine exchanges, practical travel and a broader everyday vocabulary. |
| B1 | Intermediate | Familiar work, leisure and travel situations; experiences, reasons and opinions. |
| B2 | Upper intermediate | Abstract topics, detailed discussion and more precise distinctions of meaning. |
| C1 | Advanced | Nuance, less explicit meaning, demanding texts and flexible formal or informal usage. |
| C2 | Proficient | Fine distinctions, idiomatic usage and subtle connotations in demanding contexts. |

These are our content-selection guidelines informed by the global scale, rather than a separate official vocabulary rubric. All six verb tense tables remain available for any verb; the word's level does not make every tense a prerequisite.

## Current coverage

Deck version 3 has 230 entries: 96 at A1, 34 at A2 and 25 each at B1, B2, C1 and C2. The expansion adds 25 entries per level, including eight sentence patterns, four informal or idiomatic items and one verb with all six tense tables. See [coverage and references](vocabulary.md). Do not move basic words into higher levels merely to balance the counts. New suggestions can include a level, but maintainers make the final assignment.

## Behaviour and compatibility

- The level is an exact filter. A2 selects A2 entries, rather than automatically including A1. All levels removes the filter.
- Daily mix, Learning and All words keep their existing scheduling rules within the chosen level. Search and word-type filters combine with the level in Words. Progress totals cover every level.
- Changing the selection resets the current practice queue and the widget's deck, keeping completed reviews, schedules and daily activity. Old widget taps cannot rate a card in the replacement deck.
- The widget uses at most fifteen matching words. Smaller levels produce smaller decks; the one-hour break starts after their final review. An empty level stays idle and offers Open app. Refresh and cooldown retain the selected level.
- Every published entry must contain `level`. Deck schema 1 remains compatible: older app versions ignore the added metadata, while this version accepts older caches and backups without it. Unclassified legacy words appear under All levels, rather than receiving an invented rating. New installations include the classified deck; existing installations prefer its higher deck version over an older cache.
- Keep IDs stable when correcting a level. The stable ID owns the review history, so a metadata correction does not erase learning progress. Active widget snapshots remain stable until a new deck or explicit level change.

Run `python3 scripts/validate_deck.py` before publishing. The validator enforces the six allowed labels, but language review must judge their suitability.
