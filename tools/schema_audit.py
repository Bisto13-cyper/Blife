#!/usr/bin/env python3
"""Audit Room schema JSONs 29-40 against the entities and the migrations.

KSP cannot run in every environment, so the identityHash values in
29.json-40.json are placeholders awaiting a CI regeneration commit. This
script proves everything else in those files is already exactly what Room
would generate, so that regeneration is a no-op apart from the hashes:

  1. Current entities (parsed from the Kotlin sources, in @Database order)
     match 40.json exactly: tables, field order/names/affinities/notNull/
     defaults, primary keys, indices, foreign keys (none), createSql.
  2. Every schema 29-40 is internally consistent: its createSql is exactly
     the SQL Room derives from its own fields/primaryKey, and every index
     createSql matches its name/unique/columns.
  3. Each step 28->29 ... 39->40 differs by exactly the DDL declared in
     Migrations.kt (MIGRATION_a_b_SQL): added tables, added columns (with
     affinity/notNull/default), added indices, and nothing else changed,
     removed or reordered. One honest exception, mirroring Room itself:
     Room only validates a column DEFAULT when the entity declares one
     (@ColumnInfo defaultValue), so a migration may add a column/table
     WITH a DEFAULT the entity does not declare - that is required for
     the nine sheet columns added in 30->31 / 31->32, whose entities
     shipped without defaults, so databases fresh-created at v31-v37
     have no DEFAULT clause and would crash-loop on open if the entity
     declared one now. The reverse (entity declares a default the
     migration does not create exactly) is still drift and fails.

It deliberately does NOT compute or fake identity hashes: Room's hash is
derived by its compiler. Run: python3 tools/schema_audit.py
Exit code 0 = no drift; 1 = drift printed line by line.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCHEMA_DIR = ROOT / "app/schemas/com.blife_os.bisto.data.BlifeDatabase"
ENTITY_DIR = ROOT / "app/src/main/java/com/blife_os/bisto/data/entity"
DATABASE_KT = ROOT / "app/src/main/java/com/blife_os/bisto/data/BlifeDatabase.kt"
MIGRATIONS_KT = ROOT / "app/src/main/java/com/blife_os/bisto/data/Migrations.kt"
FIRST, LAST = 29, 40

# Kotlin type -> SQLite affinity. Enum and LocalDate types go through the
# String type converters in Converters.kt, so they are TEXT.
AFFINITY = {
    "Long": "INTEGER", "Int": "INTEGER", "Boolean": "INTEGER",
    "String": "TEXT", "Float": "REAL", "Double": "REAL",
    "ByteArray": "BLOB", "LocalDate": "TEXT",
}
ENUM_TYPES = {
    "GoalStatus", "IdeaKind", "IdeaStatus", "MissedPolicy", "Priority",
    "ProjectStatus", "RecurrenceType", "SheetType", "TaskKind", "TaskStatus",
}

problems = []


def problem(msg):
    problems.append(msg)


# ---------- small Kotlin-source helpers ----------

def balanced(text, start, open_ch="(", close_ch=")"):
    """Index just past the bracket matching text[start]."""
    depth, i, in_str = 0, start, False
    while i < len(text):
        c = text[i]
        if in_str:
            if c == "\\":
                i += 1
            elif c == '"':
                in_str = False
        elif c == '"':
            in_str = True
        elif c == open_ch:
            depth += 1
        elif c == close_ch:
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    raise ValueError("unbalanced brackets")


def split_top_level(text):
    """Split on commas that are not inside brackets or strings."""
    parts, depth, in_str, start = [], 0, False, 0
    for i, c in enumerate(text):
        if in_str:
            if c == '"' and text[i - 1] != "\\":
                in_str = False
        elif c == '"':
            in_str = True
        elif c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        elif c == "," and depth == 0:
            parts.append(text[start:i])
            start = i + 1
    parts.append(text[start:])
    return [p.strip() for p in parts if p.strip()]


def strip_comments(text):
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


def kotlin_string(literal):
    """Value of a double-quoted Kotlin string literal (simple escapes)."""
    body = literal[1:-1]
    return body.replace('\\"', '"').replace("\\'", "'").replace("\\\\", "\\")


# ---------- parse entities ----------

def parse_entities():
    """{className: entity-dict in Room schema-JSON shape} from the sources."""
    entities = {}
    for path in sorted(ENTITY_DIR.glob("*.kt")):
        src = strip_comments(path.read_text())
        for m in re.finditer(r"@Entity\b", src):
            ann_end = balanced(src, src.index("(", m.start()))
            ann = src[m.start():ann_end]
            table = re.search(r'tableName\s*=\s*"([^"]+)"', ann).group(1)
            primary_keys = []
            pk_m = re.search(r"primaryKeys\s*=\s*\[([^\]]*)\]", ann)
            if pk_m:
                primary_keys = re.findall(r'"([^"]+)"', pk_m.group(1))
            indices = []
            idx_m = re.search(r"indices\s*=\s*\[", ann)
            if idx_m:
                end = balanced(ann, ann.index("[", idx_m.start()), "[", "]")
                for im in re.finditer(r"Index\b", ann[idx_m.start():end]):
                    seg = ann[idx_m.start():end]
                    i_end = balanced(seg, seg.index("(", im.start()))
                    i_ann = seg[im.start():i_end]
                    cols = re.findall(r'"([^"]+)"', i_ann)
                    indices.append({
                        "name": "index_%s_%s" % (table, "_".join(cols)),
                        "unique": "unique = true" in i_ann.replace(" ", " ")
                        and bool(re.search(r"unique\s*=\s*true", i_ann)),
                        "columnNames": cols,
                        "orders": [],
                        "createSql": index_sql(table, cols,
                                               bool(re.search(r"unique\s*=\s*true", i_ann))),
                    })
            cls = re.search(r"data class (\w+)\s*\(", src[ann_end:])
            if not cls:
                problem(f"{path.name}: @Entity for {table} has no data class")
                continue
            name = cls.group(1)
            ctor_start = ann_end + cls.end() - 1
            ctor = src[ctor_start + 1:balanced(src, ctor_start) - 1]
            fields, pk_cols, auto = [], list(primary_keys), False
            for param in split_top_level(ctor):
                vm = re.search(r"\bval\s+(\w+)\s*:\s*([A-Za-z]+)(\?)?", param)
                if not vm:
                    problem(f"{name}: unparsed constructor param {param!r}")
                    continue
                fname, ftype, nullable = vm.group(1), vm.group(2), bool(vm.group(3))
                if ftype in ENUM_TYPES:
                    affinity = "TEXT"
                elif ftype in AFFINITY:
                    affinity = AFFINITY[ftype]
                else:
                    problem(f"{name}.{fname}: unknown type {ftype}")
                    continue
                field = {"fieldPath": fname, "columnName": fname,
                         "affinity": affinity, "notNull": not nullable}
                dv = re.search(r'@ColumnInfo\(\s*defaultValue\s*=\s*("(?:[^"\\]|\\.)*")', param)
                if dv:
                    field["defaultValue"] = kotlin_string(dv.group(1))
                if "@PrimaryKey" in param:
                    pk_cols = [fname]
                    auto = bool(re.search(r"autoGenerate\s*=\s*true", param))
                fields.append(field)
            entity = {
                "tableName": table,
                "createSql": create_sql(table, fields,
                                        {"autoGenerate": auto, "columnNames": pk_cols}),
                "fields": fields,
                "primaryKey": {"autoGenerate": auto, "columnNames": pk_cols},
                "indices": indices,
                "foreignKeys": [],
            }
            entities[name] = entity
    return entities


def database_order():
    src = strip_comments(DATABASE_KT.read_text())
    m = re.search(r"entities\s*=\s*\[([^\]]*)\]", src)
    return re.findall(r"(\w+)::class", m.group(1))


def create_sql(table, fields, primary_key):
    cols = []
    for f in fields:
        col = f"`{f['columnName']}` {f['affinity']}"
        if primary_key["autoGenerate"] and primary_key["columnNames"] == [f["columnName"]]:
            col += " PRIMARY KEY AUTOINCREMENT"
        if f["notNull"]:
            col += " NOT NULL"
        if "defaultValue" in f:
            col += f" DEFAULT {f['defaultValue']}"
        cols.append(col)
    if not primary_key["autoGenerate"]:
        cols.append("PRIMARY KEY(%s)" % ", ".join(
            f"`{c}`" for c in primary_key["columnNames"]))
    return "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (%s)" % ", ".join(cols)


def index_sql(table, cols, unique):
    return ("CREATE %sINDEX IF NOT EXISTS `index_%s_%s` ON `${TABLE_NAME}` (%s)"
            % ("UNIQUE " if unique else "", table, "_".join(cols),
               ", ".join(f"`{c}`" for c in cols)))


# ---------- schema JSON checks ----------

def load_schema(version):
    data = json.loads((SCHEMA_DIR / f"{version}.json").read_text())
    if data.get("formatVersion") != 1:
        problem(f"{version}.json: formatVersion {data.get('formatVersion')!r} != 1")
    db = data["database"]
    if db["version"] != version:
        problem(f"{version}.json: database.version {db['version']} != {version}")
    if db.get("views"):
        problem(f"{version}.json: unexpected views {db['views']}")
    return db


def check_internal(db, version):
    for e in db["entities"]:
        want = create_sql(e["tableName"], e["fields"], e["primaryKey"])
        if e["createSql"] != want:
            problem(f"{version}.json {e['tableName']}: createSql drift\n"
                    f"  file: {e['createSql']}\n  room: {want}")
        for ix in e["indices"]:
            want_ix = index_sql(e["tableName"], ix["columnNames"], ix["unique"])
            want_name = "index_%s_%s" % (e["tableName"], "_".join(ix["columnNames"]))
            if ix["name"] != want_name or ix["createSql"] != want_ix or ix["orders"]:
                problem(f"{version}.json {e['tableName']}: index drift {ix} != {want_ix}")
        if e["foreignKeys"]:
            problem(f"{version}.json {e['tableName']}: unexpected foreignKeys")


def check_order(entities, db, version):
    """Room writes entities in @Database order (verified on genuine 28.json);
    for older files that is today's order restricted to their tables, since
    entities were only ever inserted into the list, never reordered."""
    want = [entities[n]["tableName"] for n in database_order()
            if entities[n]["tableName"] in {e["tableName"] for e in db["entities"]}]
    got = [e["tableName"] for e in db["entities"]]
    if got != want:
        problem(f"{version}.json: entity order drift\n  file: {got}\n  room: {want}")


def check_current(entities, db):
    order = database_order()
    if len(order) != len(db["entities"]):
        problem(f"@Database lists {len(order)} entities, "
                f"{LAST}.json has {len(db['entities'])}")
    by_table = {e["tableName"]: e for e in db["entities"]}
    for name in order:
        file_entity = by_table.get(entities[name]["tableName"])
        if file_entity is None:
            problem(f"{LAST}.json: missing table for {name}")
            continue
        want = entities.get(name)
        if want is None:
            problem(f"@Database entity {name} not parsed from sources")
            continue
        if want != file_entity:
            for key in want:
                if want[key] != file_entity.get(key):
                    problem(f"{LAST}.json {file_entity['tableName']} ({name}): "
                            f"{key} drift\n  file: {file_entity.get(key)}\n"
                            f"  code: {want[key]}")


# ---------- migration-step checks ----------

def migration_sql(a, b):
    src = strip_comments(MIGRATIONS_KT.read_text())
    m = re.search(rf"MIGRATION_{a}_{b}_SQL[^=]*=\s*listOf\(", src)
    if not m:
        problem(f"Migrations.kt: MIGRATION_{a}_{b}_SQL not found")
        return []
    end = balanced(src, m.end() - 1)
    body = src[m.end():end - 1]
    statements = []
    for chunk in split_top_level(body):
        parts = re.findall(r'"(?:[^"\\]|\\.)*"', chunk)
        statements.append("".join(kotlin_string(p) for p in parts))
    return statements


def column_def(field):
    """The `col` AFFINITY [NOT NULL] [DEFAULT x] text Room/migrations use."""
    text = f"`{field['columnName']}` {field['affinity']}"
    if field["notNull"]:
        text += " NOT NULL"
    if "defaultValue" in field:
        text += f" DEFAULT {field['defaultValue']}"
    return text


def strip_undeclared_defaults(sql, fields):
    """Remove DEFAULT clauses from migration DDL for columns whose entity
    field declares no defaultValue (see module docstring point 3). Columns
    the entity does declare a default for are left untouched, so a missing
    or different migration DEFAULT still fails the exact comparison."""
    for f in fields:
        if "defaultValue" in f:
            continue
        sql = re.sub(
            r"(`" + re.escape(f["columnName"]) +
            r"` \w+(?: PRIMARY KEY AUTOINCREMENT)?(?: NOT NULL)?)"
            r" DEFAULT (?:'(?:[^']|'')*'|[^\s,)]+)(?=[,)])",
            r"\1", sql)
        # ADD COLUMN form: the column def is the whole string, no , or ).
        sql = re.sub(
            r"^(`" + re.escape(f["columnName"]) +
            r"` \w+(?: NOT NULL)?) DEFAULT (?:'(?:[^']|'')*'|[^\s,)]+)$",
            r"\1", sql)
    return sql


def check_step(prev, cur, a, b):
    statements = migration_sql(a, b)
    prev_tables = {e["tableName"]: e for e in prev["entities"]}
    cur_tables = {e["tableName"]: e for e in cur["entities"]}

    # What the migration DDL says should appear.
    want_tables, want_columns, want_indices = {}, {}, set()
    for sql in statements:
        m = re.match(r"CREATE TABLE IF NOT EXISTS `(\w+)` \((.*)\)$", sql)
        if m:
            want_tables[m.group(1)] = sql
            continue
        m = re.match(r"ALTER TABLE `(\w+)` ADD COLUMN (.*)$", sql)
        if m:
            want_columns.setdefault(m.group(1), []).append(m.group(2))
            continue
        m = re.match(r"CREATE (UNIQUE )?INDEX IF NOT EXISTS `(\w+)` ON `(\w+)` \((.*)\)$", sql)
        if m:
            want_indices.add((m.group(3), m.group(2), bool(m.group(1)),
                              tuple(re.findall(r"`(\w+)`", m.group(4)))))
            continue
        problem(f"{a}->{b}: unrecognised migration statement {sql!r}")

    # Tables: only the migration's new ones, appended in migration order.
    added = [t for t in cur_tables if t not in prev_tables]
    removed = [t for t in prev_tables if t not in cur_tables]
    if removed:
        problem(f"{a}->{b}: tables removed {removed}")
    if set(added) != set(want_tables):
        problem(f"{a}->{b}: added tables {added} != migration {list(want_tables)}")
    for table, sql in want_tables.items():
        e = cur_tables.get(table)
        if e and e["createSql"].replace("${TABLE_NAME}", table) != \
                strip_undeclared_defaults(sql, e["fields"]):
            problem(f"{a}->{b} {table}: createSql != migration CREATE\n"
                    f"  json: {e['createSql']}\n  migr: {sql}")

    # Columns and indices per surviving table.
    got_indices = set()
    for table, before in prev_tables.items():
        after = cur_tables.get(table)
        if after is None:
            continue
        before_cols = [f["columnName"] for f in before["fields"]]
        after_cols = [f["columnName"] for f in after["fields"]]
        if [c for c in after_cols if c in before_cols] != before_cols:
            problem(f"{a}->{b} {table}: existing columns reordered/removed "
                    f"{before_cols} -> {after_cols}")
        for old in before["fields"]:
            new = next((f for f in after["fields"]
                        if f["columnName"] == old["columnName"]), None)
            if new != old:
                problem(f"{a}->{b} {table}.{old['columnName']}: field changed "
                        f"{old} -> {new}")
        # A new column may sit mid-entity (roadmaps.stableId); Room compares
        # columns by name, so position is the entity's, not the ALTER's.
        added_cols = [column_def(f) for f in after["fields"]
                      if f["columnName"] not in before_cols]
        want_cols = [strip_undeclared_defaults(c, after["fields"])
                     for c in want_columns.get(table, [])]
        if sorted(added_cols) != sorted(want_cols):
            problem(f"{a}->{b} {table}: added columns {added_cols} "
                    f"!= migration {want_columns.get(table, [])}")
        if after["primaryKey"] != before["primaryKey"]:
            problem(f"{a}->{b} {table}: primaryKey changed")
        if after["foreignKeys"] != before["foreignKeys"]:
            problem(f"{a}->{b} {table}: foreignKeys changed")
        before_ix = {ix["name"] for ix in before["indices"]}
        for ix in after["indices"]:
            if ix["name"] not in before_ix:
                got_indices.add((table, ix["name"], ix["unique"],
                                 tuple(ix["columnNames"])))
        lost_ix = before_ix - {ix["name"] for ix in after["indices"]}
        if lost_ix:
            problem(f"{a}->{b} {table}: indices removed {lost_ix}")
    for table in want_tables:
        e = cur_tables.get(table)
        if e:
            for ix in e["indices"]:
                got_indices.add((table, ix["name"], ix["unique"],
                                 tuple(ix["columnNames"])))
    stray = set(want_columns) - set(prev_tables)
    if stray:
        problem(f"{a}->{b}: migration adds columns to unknown tables {stray}")
    if got_indices != want_indices:
        problem(f"{a}->{b}: added indices {sorted(got_indices)} "
                f"!= migration {sorted(want_indices)}")


def main():
    entities = parse_entities()
    schemas = {v: load_schema(v) for v in range(FIRST - 1, LAST + 1)}
    for v in range(FIRST, LAST + 1):
        check_internal(schemas[v], v)
        check_order(entities, schemas[v], v)
        check_step(schemas[v - 1], schemas[v], v - 1, v)
    check_current(entities, schemas[LAST])
    if problems:
        print(f"SCHEMA DRIFT ({len(problems)}):")
        for p in problems:
            print(" -", p)
        return 1
    print(f"OK: schemas {FIRST}-{LAST} match entities + migrations exactly; "
          "only identityHash/setupQueries hash await KSP regeneration.")
    for v in range(FIRST, LAST + 1):
        print(f"  {v}.json identityHash={schemas[v]['identityHash']!r} (placeholder)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
