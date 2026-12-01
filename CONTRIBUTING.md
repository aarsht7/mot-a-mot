# Contributing vocabulary

You can help without editing code or preparing JSON. Suggest words, verbs or short sentences; maintainers turn reviewed suggestions into complete learning cards.

## The easiest route

Open [Suggest words (quick list)](https://github.com/aarsht7/mot-a-mot/issues/new?template=01-word-suggestions.yml) and paste one English–French pair per line:

```text
umbrella | un parapluie
to choose | choisir
See you tomorrow! | À demain !
```

Only the list is required. Topic, context and reference links are optional. If a translation is uncertain, mention that in the notes. Include a noun's article if you know it. A small topical batch is easiest to review. Search existing words and issues when convenient; maintainers also check duplicates.

For a single entry with grammar and examples, use [Suggest a word with details](https://github.com/aarsht7/mot-a-mot/issues/new?template=02-detailed-word.yml). The form asks for French, English, word type, topic, noun gender or Not a noun, and a translated example. It also offers fields for conjugations, usage notes, references and a suggested ID. You may leave uncertain verb forms for maintainers to complete.

Both GitHub routes require a GitHub account and access to this repository. For a private repository, only people with access can use its issue forms; for a public repository, issue contents are public. Suggestions are proposals: submitting an issue does not change the app's deck.

## Without a GitHub account

An account-free receiving channel has not been configured yet. The Android app currently does not submit vocabulary suggestions. Possible additions are:

| Route | What the contributor does | What the project must configure |
| --- | --- | --- |
| Draft and share | Writes pairs in the app, then chooses a destination in Android's sharing menu. | A draft/share feature; contributors still choose a recipient or destination. |
| Email | Opens a prefilled draft to the project and taps Send in their email app. | A receiving email address and an app link. Contributors need a configured email app. |
| Public form | Opens a form and submits pairs into a central response inbox. | A published form URL that accepts responses without sign-in, plus an app link. |

The recommended receiving route is a public form. It can ask for the same minimal fields as the quick issue form. Before linking it, verify in a signed-out browser that responses do not require an account. For Google Forms, publish to Anyone with the link, keep sign-in restrictions and Limit to 1 response off, and avoid verified-email collection and file uploads if account-free submissions are required. Do not expose response summaries publicly. See [Google's responder settings](https://support.google.com/docs/answer/2839588).

Forms and email provide contribution intake, rather than automatic word publication. Maintainers still review entries and update the public deck. No Firebase or Supabase integration is required for these routes. A fully native form that submits directly to GitHub without contributor accounts would require a backend relay with server-side credentials; a GitHub token must never be embedded in the APK.

## Maintainer review and publication

1. Check whether the word and intended meaning already exist in `content/deck.json`. Avoid duplicate entries; keep existing IDs stable. Never reuse an ID for an unrelated meaning.
2. Verify the French, English sense, spelling and accents. The deck language is `fr-FR`; record useful regional or register differences in `note`.
3. Add the word type and topic. For nouns, verify the article and gender. For adjectives, add feminine-form or agreement notes where helpful. Do not assign grammatical gender to verbs.
4. Write a short, natural French example and a faithful English translation. Use original examples or material whose reuse is permitted, and retain relevant attribution.
5. For a verb, complete and check all six tenses and all six subject forms. An incomplete suggestion can remain open until it is ready.
6. Add the completed entry in a pull request, increment the deck's `version`, and run `python3 scripts/validate_deck.py`. The validator checks structure, not the truth of a translation; language review is still required.
7. Merge the reviewed change to `main` and link the change from the original suggestion. Users fetch the new content through **Settings → Update words**. A vocabulary-only change does not require a new APK.

## Complete published entry format

Contributors using the quick form do not need to supply this structure. It is the contract maintainers must satisfy before publication.

| Field | Requirement |
| --- | --- |
| `id` | Unique, stable, 1–80 lowercase ASCII letters, digits or hyphens. |
| `french` | Required nonblank display text, at most 500 characters. Include the article for nouns and the infinitive for verbs. |
| `english` | Required nonblank translation for this sense, at most 500 characters. |
| `kind` | Exactly `noun`, `verb`, `adjective`, `adverb` or `phrase`. |
| `gender` | For nouns, exactly `m`, `f` or `m/f`. Omit or set to `null` for other word types. |
| `topic` | Required nonblank topic, at most 500 characters. |
| `example` | Required nonblank French example, at most 500 characters. |
| `exampleEnglish` | Required nonblank English translation of that example, at most 500 characters. |
| `note` | Optional usage/grammar note, at most 1,000 characters. |
| `conjugations` | For verbs, all six supported tense keys, each with six nonblank strings of at most 160 characters. Omit or use `{}` for other word types. |

The six verb tense keys are **Présent**, **Passé composé**, **Imparfait**, **Futur simple**, **Conditionnel** and **Subjonctif**. Every array uses **je/j’, tu, il/elle/on, nous, vous, ils/elles** order. Store the conjugated verb form without its subject pronoun; include the auxiliary in compound tenses and reflexive pronouns where applicable. Put agreement explanations in `note` rather than silently dropping them.

Example noun entry:

```json
{
  "id": "parapluie",
  "french": "un parapluie",
  "english": "an umbrella",
  "kind": "noun",
  "gender": "m",
  "topic": "Everyday objects",
  "example": "Je prends un parapluie parce qu’il pleut.",
  "exampleEnglish": "I am taking an umbrella because it is raining."
}
```

Do not duplicate this example if the same entry is already present. The complete file retains `schemaVersion: 1` and `language: "fr-FR"`; `version` is a positive integer incremented for each published deck update. The deck must contain 1–5,000 words and stay within the app's 2 MiB download limit.
