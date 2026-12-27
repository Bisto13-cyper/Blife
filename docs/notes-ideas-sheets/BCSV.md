# BCSV — Blife's native sheet format

BCSV is how a Blife sheet (or a global sheet model) travels as a file without
losing what makes it a Blife sheet. CSV remains the plain interoperability
format: a header line and displayed values, readable by any spreadsheet, and
explicitly unable to carry types, formulas, rules, views, images or references.
The export UI says which is which before writing, and lists anything the chosen
format cannot preserve.

Implementation: `core/SheetExchange.kt` (encode/decode/validate),
`core/SheetImport.kt` (preview, merge planning, asset remapping, reference
resolution). No new dependency: the JSON is the app's own `MiniJson`.

## Versions

| Version | Shape | Reader |
|---|---|---|
| 1 | Magic line + JSON; columns as name/kind objects, rows as string arrays | read |
| 2 | Typed cells, rules, views, special rows, theme; rows as cell arrays | read |
| 3 | Current. Sheet object, rows keyed by column id, assets, references, identity fields | read/write |

A file whose magic version or `schemaVersion` is newer than this build is
refused **by number**, never half-read. A v3 file whose `schemaVersion`
disagrees with its magic line is refused as unreadable. Unknown fields from a
newer minor writer (top level and inside `sheet`) are preserved verbatim,
named in the import preview warnings, and re-exported unchanged. Unknown
cell/column/view/rule types likewise round-trip verbatim in their slot.

## Version 3 layout

```
#BLIFE-BCSV 3
{
  "schemaVersion": 3,
  "app": "Blife",
  "kind": "sheet" | "model",
  "exportedAt": 1735689600000,
  "sheet": {
    "stableId": "…",              // sheet/model stable UUID (Phase 7); blank in older files
    "sourceModelStableId": "…",   // global model this sheet came from, if known
    "title": "Physics",
    "description": "…",           // model description / sheet note companion
    "note": "…",
    "type": "SIMPLE|EXAMES|BER|WEIGHTED",
    "restrictScores": true,
    "tint": "auto|#RRGGBB|…",
    "groupPath": ["Study", "Term 1"],
    "cover": {"asset": "images/…"} | {"uri": "content://…"} | null,
    "theme": {"name": "…", "ground": "…", "ink": "…", "header": "…", "computed": "…"}
  },
  "columns": [
    {"id": "uuid", "name": "Score", "kind": "NUMBER", "rule": "NUMBER",
     "type": "number", "choices": [], "formula": [], "formulaExpr": "",
     "op": "PLUS", "wordMin": null, "word": ""}
  ],
  "bands": [{"min": 85, "color": "GREEN", "hex": "#00AA55"}],
  "specialRows": {"v": 2, "rows": [ … ]},          // codec v2 envelope
  "conditionalRules": {"v": 2, "rules": [ … ]},    // codec v2 envelope
  "views": [
    {"id": "…", "name": "Board", "kind": "BOARD",
     "config": {"v": 2, "sort": [{"columnId": "uuid", "ascending": false}],
                "filters": [{"columnId": "uuid", "query": "…"}],
                "groupByColumnId": "uuid", "visibleColumnIds": ["uuid"],
                "titleColumnId": "", "dateColumnId": ""}}
  ],
  "rows": [
    {"id": "row-stable-id", "createdAt": 1000, "updatedAt": 2000,
     "cells": {"<columnId>": <typed cell>, …}}
  ],
  "references": [
    {"row": 0, "rowId": "…", "columnId": "uuid", "targetKind": "person",
     "targetId": "<stableId>", "targetStableId": "<stableId>",
     "snapshotLabel": "Ali", "mode": "live", "snapshotAt": 0,
     "snapshotImage": ""}
  ],
  "assets": [
    {"path": "images/a.jpg", "mime": "image/jpeg", "size": 12345,
     "sha256": "<hex>", "base64": "…"}
  ]
}
```

Typed cells are the codec v2 envelope: a plain JSON string is a text cell,
anything else is `{"t": <type>, "v": <canonical value>, "label": <snapshot>}`.
Columns are addressed everywhere by stable UUID (writer ensures ids), so
renames never break formulas, rules, views or special rows. Row `id` is the
row's stable UUID (Phase 7; blank in pre-Phase-7 files, tolerated); row
timestamps travel too. Reference cells carry `mode`/`kind`/`snapshotAt`/
`image` in their envelope since Phase 7.

## Validation (before anything is written)

Parsing only validates; commit is a separate, explicit step. Refused, with a
named problem the UI can say in words:

- not a BCSV file, damaged JSON, unknown sheet `type`/`kind` (v3);
- future magic or schema version (refused by number);
- no columns, or more than the app's column cap;
- duplicate column/row/asset identities;
- positional formula/special-row references outside the table, special-row
  column ids that do not exist, references pointing at a missing row/column
  or with an unknown target kind;
- oversize: file text, row count, cell count, view/rule/special-row counts,
  per-asset and total asset bytes, single-cell length (caps in
  `SheetExchange`: 64 MiB text, 100k rows, 2M cells, 512 assets, 16 MiB per
  asset, 64 MiB total assets);
- unsafe asset paths (anything outside `images/` or `assets/`, absolute paths,
  `..`, backslashes, empty segments), invalid base64, declared size or
  SHA-256 not matching the decoded bytes.

Non-fatal findings are reported in the preview instead of silently dropped:
unknown preserved fields, unknown-type cells, cells for undefined columns,
image cells whose file is not embedded, and references that do not resolve
in this data environment.

## Import: preview, then an explicit conflict choice

1. **Preview** — title/kind, rows, columns, views, rules, embedded images and
   their size, references and how many are unresolved, group path, warnings.
   Nothing is written yet; cancelling writes nothing.
2. **Create new** (default) — a new sheet (group path created/found nested) or
   a new model. Existing data is untouched. A model whose name or exact shape
   already exists is refused, as before.
3. **Merge** (sheets) — only when column identity matches exactly (same column
   ids and types; order may differ, cells remap by id), so a merge can never
   misalign or drop a column. Rows with a matching stable row id update that
   row; other incoming rows append; existing rows are never deleted. Row ids
   are real stable UUIDs since Phase 7, so merge matching is exact; rows from
   older files without ids append and the plan warnings say so.
   Views merge by name+kind. The sheet's own configuration stays its own.
4. **Replace** — only after picking the target and an explicit confirmation
   naming it. The sheet row keeps its id/group/position/creation time;
   configuration, rows and views are replaced in one transaction. A model
   replace keeps the model id/creation time. There is no partial overwrite:
   the database change is a single Room transaction.

Assets are remapped before writing to content-addressed names
(`images/<sha256>.<ext>`), image cells and cover rewritten to match, identical
content reused, and a crafted path can therefore never overwrite an existing
file. Asset files are written first (via a temp file + rename); if the
transaction then fails, newly written files that nothing references are
deleted again — no orphans. After a replace, image files the old sheet used
are deleted only when no remaining row/cover references them. Export temp
files are the system document picker's; the app writes the chosen file
directly and keeps no temp copy.

## References

Person/relation cells travel twice: as the typed cell (stable id + label +
mode) and as an explicit `references` entry with `targetKind`,
`targetStableId`, `mode` (`live`/`snapshot`), `snapshotAt` and
`snapshotImage`. On import, live references resolve by stable id against any
local kind (legacy person references by their old numeric id); a snapshot
reference is never unresolved — its copied label is the value. Anything else
unresolved stays visibly unresolved with its last-known label and is counted
in the preview. References are never silently repointed at a guessed target.

Identity on import (Phase 7): create-new preserves an unknown sheet/model/row
stable id; if the sheet id is already held here, the preview says so and
create-new keeps both under a fresh identity, while merge/replace update the
existing sheet (which keeps its identity). Row ids are preserved unless held
by another sheet's row, in which case that row mints a fresh id. Replace
keeps the target sheet's identity; rows not carried over lose their relations.

## CSV, honestly

- Export: header + displayed/computed values, RFC 4180 quoting, formula
  injection escaping (leading `= + - @`, including after whitespace, gets an
  apostrophe guard), and a warning list naming everything CSV cannot carry.
- Import: delimiter sniffing (comma/semicolon/tab), quoted fields with
  embedded delimiters/newlines, BOM tolerated, the export guard apostrophe
  undone, Arabic-Indic digits understood. Column types are inferred only
  when every non-empty value fits (number/date/boolean; leading-zero
  identifiers stay text), and the delimiter plus each inferred type is
  reported in the preview warnings. The same preview/conflict flow applies.

## Evolution rules

- Bump the magic + `schemaVersion` together for any incompatible change;
  keep readers for every previous version.
- Additive fields need no bump: unknown fields are preserved, so a newer
  minor writer's data survives a round trip through this build.
- Never repurpose a field name; add a new one and keep reading the old.
- Caps may grow, never shrink below what a previous writer could emit.
