"""Checks generated commands against the official command tree and registries.
Usage: python3 -I check_commands.py <commands.txt> <mcmeta summary checkout>"""
import json, re, sys

lines = open(sys.argv[1]).read().splitlines()
tree = json.load(open(sys.argv[2] + "/commands/data.json"))
reg = json.load(open(sys.argv[2] + "/registries/data.json"))
sounds = json.load(open(sys.argv[2] + "/sounds/data.json"))


def split(s):
    """Space-separated words, keeping brackets and quoted strings together."""
    out, cur, depth, quote, i = [], "", 0, "", 0
    while i < len(s):
        ch = s[i]
        if quote:
            if ch == "\\":
                cur += s[i:i + 2]
                i += 2
                continue
            if ch == quote:
                quote = ""
        elif ch == '"':
            quote = ch
        elif ch in "{[":
            depth += 1
        elif ch in "}]":
            depth -= 1
        elif ch == " " and depth == 0:
            out.append(cur)
            cur = ""
            i += 1
            continue
        cur += ch
        i += 1
    assert depth == 0 and not quote, "unbalanced"
    return out + [cur]


WIDTH = {"minecraft:vec3": 3, "minecraft:rotation": 2, "minecraft:vec2": 2, "minecraft:block_pos": 3}
NUMBER = re.compile(r"^-?\d+(\.\d+)?$")


def fits(parser, word):
    if parser in ("brigadier:float", "brigadier:integer", "brigadier:double", "minecraft:time"):
        return bool(NUMBER.match(word))
    if parser == "minecraft:swing_animation":
        return word in ("none", "whack", "stab")
    return True


def walk(node, words):
    if not words:
        return bool(node.get("executable"))
    if "redirect" in node:
        return walk(tree["children"][node["redirect"][0]], words)
    kids = node.get("children") or (tree["children"] if node is run_node else {})
    for name, kid in kids.items():
        if kid["type"] == "literal":
            if words[0] == name and walk(kid, words[1:]):
                return True
        else:
            n = WIDTH.get(kid.get("parser"), 1)
            if len(words) >= n and all(fits(kid.get("parser"), w) for w in words[:n]) and walk(kid, words[n:]):
                return True
    return False


run_node = tree["children"]["execute"]["children"]["run"]
errors = []
strip = lambda x: x.replace("minecraft:", "")
for line in lines:
    w = split(line)
    if not walk(tree, w):
        errors.append("syntax: " + line)
    if w[0] == "summon" and strip(w[1]) not in reg["entity_type"]:
        errors.append("entity: " + line)
    if w[0] == "particle" and re.split(r"[{]", w[1])[0] not in reg["particle_type"]:
        errors.append("particle: " + line)
    if w[0] == "playsound" and strip(w[1]) not in sounds:
        errors.append("sound: " + line)
    if "block_state:{Name" in line:
        errors.append("pre-26.3 block state: " + line)
    for item in re.findall(r'(?:with |(?:item|FireworksItem):\{id:")minecraft:([a-z_]+)', line):
        if item not in reg["item"]:
            errors.append("item: " + item)
    for block in re.findall(r'block_state:(?:\{id:)?"minecraft:([a-z_]+)', line):
        if block not in reg["block"]:
            errors.append("block: " + block)

print(f"{len(lines)} distinct commands checked, {len(errors)} problems")
for e in sorted(set(errors))[:30]:
    print(e[:220])
sys.exit(1 if errors else 0)
