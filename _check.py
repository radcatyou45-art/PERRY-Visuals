import pathlib
for v in ["1.16.5","1.21.4","1.21.11"]:
    p = pathlib.Path(f"mods/{v}/src/main/java/ru/perry/visuals/PerryVisualsClient.java")
    s = p.read_text(encoding="utf-8")
    print(v, "len", len(s), "braces", s.count("{"), s.count("}"), "bom", s.startswith("\ufeff"), "paren", s.count("("), s.count(")"))
