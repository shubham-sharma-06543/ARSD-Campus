#!/usr/bin/env python3
"""Check every use in this repo against the declaration it should match.

This exists because the project's CI has not run since 11:16 UTC on 2026-12-16, so nothing has been
compiled since then. It is not a compiler and does not replace one. It catches the class of error that
a compiler catches first and that is invisible to reading a diff for logic:

  1. an import of a project symbol that no longer exists under that name;
  2. an R.string / R.plurals reference with no entry in res/values;
  3. a named argument at a call site that is not a parameter of the declaration it names;
  4. a resource function called without its import;
  5. an import nothing in the file uses (reported, does not fail).

What it does NOT catch, and a compiler does: a property that does not exist on the type of a value
(`snapshot.profile.mentor` - the mentor is a field of Snapshot, not of Profile - passes this scan),
library symbols, types, overload resolution, and anything about values. A member-chain check was
written and removed: without real type resolution it reported 183 false positives on this tree.

Exit code is 1 when checks 1-4 find anything, so it can gate a build once CI runs again.

Usage:  python3 scripts/symbol_pass.py [--root .]
"""

import argparse
import os
import re
import sys

SOURCE_ROOTS = ("app/src/main/java", "app/src/test/java", "app/src/androidTest/java")
RES_FILES = (
    "app/src/main/res/values/strings.xml",
    "app/src/main/res/values/plurals.xml",
)
# Generated at build time: no source declaration exists for them.
GENERATED = {"R", "BuildConfig"}
# Used only through `by` delegation or an operator, so the simple name never appears in the source.
IMPLICIT_USE = {
    "getValue", "setValue", "provideDelegate", "plusAssign", "minusAssign", "contains", "iterator",
    "next", "hasNext", "compareTo", "invoke", "get", "set", "unaryMinus", "component1", "component2",
    "component3",
}
DECL_MODIFIERS = (
    "public", "internal", "private", "protected", "open", "abstract", "sealed", "data", "enum",
    "annotation", "inline", "suspend", "operator", "override", "const", "lateinit", "companion",
    "external", "tailrec", "value", "expect", "actual",
)
DECL_RE = re.compile(
    r"^\s*(?:@\w+(?:\([^)]*\))?\s*)*"
    r"(?:(?:" + "|".join(DECL_MODIFIERS) + r")\s+)*"
    r"(?:fun\s+(?:<[^>]*>\s*)?(?:[\w.<>,\s\[\]?]+\.)?(\w+)\s*\("
    r"|(?:class|interface|object|typealias)\s+(\w+)"
    r"|(?:val|var)\s+(\w+))",
    re.M,
)


def strip_comments(text):
    """Remove comments without touching string URLs: `//` after a colon is a URL, not a comment."""
    text = "\n".join(re.sub(r"(?<!:)//.*$", "", line) for line in text.split("\n"))
    return re.sub(r"/\*.*?\*/", "", text, flags=re.S)


def kt_files(root):
    for source_root in SOURCE_ROOTS:
        base = os.path.join(root, source_root)
        for dirpath, _, filenames in os.walk(base):
            for name in sorted(filenames):
                if name.endswith(".kt"):
                    yield os.path.join(dirpath, name)


def balanced(text, open_index):
    """The text inside the bracket that opens at open_index, honouring nesting."""
    pairs = {"(": ")", "[": "]", "{": "}", "<": ">"}
    depth = 0
    for i in range(open_index, len(text)):
        ch = text[i]
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            depth -= 1
            if depth == 0:
                return text[open_index + 1:i]
    return ""


def split_top_level(text, separator=","):
    # Only round, square and curly brackets nest. Angle brackets do not: "->" in a parameter type is
    # a greater-than sign, and counting it as a closing bracket makes every parameter after it
    # disappear. A comma inside a generic type splits a part, and that part is dropped, which is
    # harmless because a type is not a parameter name.
    parts, depth, current = [], 0, ""
    for ch in text:
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            depth -= 1
        if ch == separator and depth == 0:
            parts.append(current)
            current = ""
        else:
            current += ch
    parts.append(current)
    return parts


def parameter_names(declaration_body):
    names = set()
    for part in split_top_level(declaration_body):
        part = part.strip()
        if not part:
            continue
        name = part.split(":")[0]
        name = re.sub(r"^(?:(?:" + "|".join(DECL_MODIFIERS) + r"|val|var)\s+)+", "", name).strip()
        if re.fullmatch(r"\w+", name):
            names.add(name)
    return names


def collect_declarations(files):
    """simple name -> list of (parameter-name set, declaring file, is private)"""
    declarations = {}
    for path in files:
        source = strip_comments(open(path, encoding="utf-8").read())
        # Matched against the whole file with re.M, so a match's indices point into `source`; matching
        # line by line and then searching `source` finds the wrong bracket.
        for match in re.finditer(DECL_RE, source):
            if not match:
                continue
            function, type_name, property_name = match.groups()
            name = function or type_name or property_name
            # A private declaration is visible only in its own file, so a same-named call in another
            # file is not a call to it. Without this, a private test helper named `item` made every
            # LazyListScope `item(key = ...)` in the app look like a bad call.
            is_private = bool(re.search(r"\bprivate\b", match.group(0)))
            params = set()
            if function:
                open_index = source.find("(", match.end() - 1)
                params = parameter_names(balanced(source, open_index))
            elif type_name:
                # a data class's constructor parameters are its properties
                open_index = source.find("(", match.end() - 1)
                if open_index != -1:
                    params = parameter_names(balanced(source, open_index))
            declarations.setdefault(name, []).append((params, path, is_private))
    return declarations


def check_imports(files, declarations):
    problems = []
    for path in files:
        for line in open(path, encoding="utf-8"):
            match = re.match(r"import\s+com\.arsdportal\.([\w.]+)", line)
            if not match:
                continue
            last = match.group(1).split(".")[-1]
            if last in GENERATED or last == "*":
                continue
            if last not in declarations:
                problems.append((path, line.strip(), "import does not resolve to a declaration"))
    return problems


def check_resources(root, files):
    known = set()
    for relative in RES_FILES:
        path = os.path.join(root, relative)
        if os.path.exists(path):
            known |= set(re.findall(r'<(?:string|plurals)\s+name="([^"]+)"', open(path, encoding="utf-8").read()))
    problems = []
    for path in files:
        source = open(path, encoding="utf-8").read()
        for kind, name in re.findall(r"R\.(string|plurals)\.(\w+)", source):
            if name not in known:
                problems.append((path, f"R.{kind}.{name}", "no entry in res/values"))
    return problems


CALL_RE = re.compile(r"(?<![\w.])(\w+)\s*\(")


def imported_from_libraries(path):
    """Simple names this file imports from outside the project: a call to one of these is not ours."""
    names = set()
    for line in open(path, encoding="utf-8"):
        match = re.match(r"import\s+([\w.]+)", line)
        if not match:
            continue
        package = match.group(1)
        if package.startswith("com.arsdportal."):
            continue
        names.add(package.split(".")[-1])
    return names


def check_named_arguments(files, declarations):
    problems = []
    for path in files:
        library_names = imported_from_libraries(path)
        source = strip_comments(open(path, encoding="utf-8").read())
        for match in CALL_RE.finditer(source):
            name = match.group(1)
            declared = declarations.get(name)
            if declared is None or name in library_names:
                continue
            parameter_sets = [
                parameters for parameters, declared_in, is_private in declared
                if not is_private or declared_in == path
            ]
            if not parameter_sets:
                continue
            if True:
                call = balanced(source, match.end() - 1)
                named = set()
                for argument in split_top_level(call):
                    argument = argument.strip()
                    found = re.match(r"^(\w+)\s*=(?!=)", argument)
                    if found:
                        named.add(found.group(1))
                if not named:
                    continue
                if any(named <= parameters for parameters in parameter_sets):
                    continue
                # A declaration's own parameter list reads as named arguments to this scan; a
                # declaration whose parameters are the ones named is not a call site.
                if any(named == parameters for parameters in parameter_sets):
                    continue
                problems.append(
                    (path, f"{name}(... {', '.join(sorted(named))})",
                     "named argument is not a parameter of the declaration")
                )
    return problems


RESOURCE_FUNCTIONS = (
    "stringResource", "pluralStringResource", "painterResource", "dimensionResource",
    "stringArrayResource", "integerResource", "boolResource", "colorResource",
)


def check_resource_imports(files):
    """A resource function used without its import.

    This is the exact shape of the error that broke the build tonight: the words moved into the string
    file and `stringResource` was called with only `pluralStringResource` imported. A compiler calls it
    an unresolved reference; this calls it a missing import.
    """
    problems = []
    for path in files:
        source = open(path, encoding="utf-8").read()
        imports = set()
        for line in source.split("\n"):
            match = re.match(r"import\s+([\w.]+)", line)
            if match:
                imports.add(match.group(1).split(".")[-1])
        body = strip_comments(source)
        for function in RESOURCE_FUNCTIONS:
            if function in imports:
                continue
            if re.search(r"(?<![\w.])" + function + r"\s*\(", body):
                problems.append((path, function + "(...)", "used without its import"))
    return problems


def check_unused_imports(files):
    findings = []
    for path in files:
        raw = open(path, encoding="utf-8").read()
        lines = raw.split("\n")
        body = strip_comments("\n".join(line for line in lines if not line.startswith("import ")))
        for line in lines:
            match = re.match(r"import\s+([\w.]+)(?:\s+as\s+(\w+))?", line)
            if not match:
                continue
            name = match.group(2) or match.group(1).split(".")[-1]
            if name == "*" or name in IMPLICIT_USE:
                continue
            if not re.search(r"(?<![\w])" + re.escape(name) + r"(?![\w])", body):
                findings.append((path, line.strip(), "import is not used in this file"))
    return findings


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=".")
    arguments = parser.parse_args()
    root = arguments.root
    files = list(kt_files(root))
    if not files:
        print(f"symbol_pass: no Kotlin sources under {root}", file=sys.stderr)
        return 2
    declarations = collect_declarations(files)

    failures = []
    failures += check_imports(files, declarations)
    failures += check_resources(root, files)
    failures += check_named_arguments(files, declarations)
    failures += check_resource_imports(files)
    warnings = check_unused_imports(files)

    for path, subject, reason in failures:
        print(f"FAIL {os.path.relpath(path, root)}: {subject} - {reason}")
    for path, subject, reason in warnings:
        print(f"warn {os.path.relpath(path, root)}: {subject} - {reason}")
    print(
        f"symbol_pass: {len(files)} files, {len(declarations)} declared names, "
        f"{len(failures)} failures, {len(warnings)} warnings"
    )
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
