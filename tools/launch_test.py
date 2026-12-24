"""Start Fabric 26.4 (KnotClient) in a throwaway game folder with the launcher's own Java, libraries and assets.
Usage: launch_test.py <game_dir> [-Dname=value ...] [-XX:flag ...] [--player=name] [extra game args...]
Arguments starting with -D or -XX: go to the JVM, the rest to the game. The player's name
is TetherDev unless given. Prints the pid; the game's output goes to
<game_dir>/stdout.log."""
import json, os, subprocess, sys
M = os.path.expanduser("~/Library/Application Support/minecraft")
game_dir = os.path.abspath(sys.argv[1])
jvm_extra = [a for a in sys.argv[2:] if a.startswith(("-D", "-XX:"))]
extra = [a for a in sys.argv[2:] if not a.startswith(("-D", "-XX:", "--player="))]
player = next((a.partition("=")[2] for a in sys.argv[2:] if a.startswith("--player=")), "TetherDev")
java = f"{M}/runtime/java-runtime-epsilon/mac-os-arm64/java-runtime-epsilon/jre.bundle/Contents/Home/bin/java"
fabric = json.load(open(f"{M}/versions/fabric-loader-0.20.1-26.4/fabric-loader-0.20.1-26.4.json"))
vanilla = json.load(open(f"{M}/versions/26.4/26.4.json"))

def allowed(rules):
    if not rules: return True
    ok = False
    for r in rules:
        os_ = r.get("os", {})
        match = ("name" not in os_ or os_["name"] == "osx") and ("arch" not in os_ or os_["arch"] in ("arm64", "aarch64"))
        if match: ok = r["action"] == "allow"
    return ok

def path(name):
    parts = name.split(":"); g, a, v = parts[:3]; c = "-" + parts[3] if len(parts) > 3 else ""
    return f"{M}/libraries/{g.replace('.', '/')}/{a}/{v}/{a}-{v}{c}.jar"

cp, missing = [], []
for lib in fabric["libraries"] + vanilla["libraries"]:
    if not allowed(lib.get("rules")): continue
    if lib["name"].endswith(("natives-macos", "macos-x86_64", "osx-x86_64")) and any(
            l["name"] == lib["name"] + "-arm64" for l in vanilla["libraries"]): continue
    p = path(lib["name"])
    (cp if os.path.exists(p) else missing).append(p)
cp.append(f"{M}/versions/26.4/26.4.jar")
if missing: print("missing libraries:", *missing, sep="\n  ", file=sys.stderr)
natives = os.path.join(game_dir, "natives"); os.makedirs(natives, exist_ok=True)
cmd = [java, "-XstartOnFirstThread", "-Xmx3G", "-XX:StackShadowPages=32", "--enable-native-access=ALL-UNNAMED",
       "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED",
       f"-Djava.library.path={natives}/java", f"-Djna.tmpdir={natives}/jna",
       f"-Dorg.lwjgl.system.SharedLibraryExtractPath={natives}/lwjgl", f"-Dio.netty.native.workdir={natives}/netty",
       *fabric["arguments"]["jvm"], *jvm_extra, "-cp", ":".join(cp), fabric["mainClass"],
       "--username", player, "--version", fabric["id"], "--gameDir", game_dir,
       "--assetsDir", f"{M}/assets", "--assetIndex", vanilla["assets"],
       "--uuid", "00000000-0000-0000-0000-000000000000", "--accessToken", "0", "--versionType", "release", *extra]
for d in ("java", "jna", "lwjgl", "netty"): os.makedirs(os.path.join(natives, d), exist_ok=True)
out = open(os.path.join(game_dir, "stdout.log"), "w")
p = subprocess.Popen(cmd, cwd=game_dir, stdout=out, stderr=subprocess.STDOUT, start_new_session=True)
print(p.pid)
