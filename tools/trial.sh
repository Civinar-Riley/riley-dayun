#!/usr/bin/env bash
# Linux test launcher for isolated client worlds and loopback-only servers.
# Prepare with: ./gradlew -Pverification classes createClientLaunchScript createServerLaunchScript
set -euo pipefail
mode=${1:-}
case "$mode" in
    creative|terrain|solo|duo|fleet) ;;
    *) echo 'Usage: bash tools/trial.sh creative|terrain|solo|duo|fleet' >&2; exit 2 ;;
esac
root=$(cd "$(dirname "$0")/.." && pwd -P)
classes="$root/build/classes/java/main"
if [[ ! -f "$classes/io/github/civinarriley/dayun/FleetTrial.class" ]]; then
    echo 'Run the verification build first (see docs).' >&2; exit 1
fi
trial=$(mktemp -d "$root/build/$mode.XXXXXX")
echo "Trial logs: $trial"
export LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null LP_NUM_THREADS=2 MESA_SHADER_CACHE_DIR="$root/build/mesa"

function run_game() {
    local side=$1 name=$2 heap=$3 base="$root/build/moddev/$1Run"
    shift 3
    mkdir -p "$trial/$name"
    cd "$trial/$name"
    local -a display=()
    if [[ $side == client ]]; then
        display=(xvfb-run -a -s '-screen 0 1920x1080x24')
        cat > options.txt <<EOF
version:3955
lang:zh_cn
guiScale:2
graphicsMode:1
renderDistance:6
simulationDistance:6
bobView:false
enableVsync:false
maxFps:$fps
tutorialStep:none
skipMultiplayerWarning:true
onboardAccessibility:false
pauseOnLostFocus:false
showSubtitles:false
particles:2
autoJump:false
renderClouds:false
entityShadows:true
prioritizeChunkUpdates:2
EOF
    fi
    exec "${display[@]}" timeout 285 java -Xmx"${heap}m" -XX:ActiveProcessorCount=2 \
        "@${base}Classpath.txt" "@${base}VmArgs.txt" \
        "-Dfml.modFolders=riley_dayun%%$classes:riley_dayun%%$root/build/resources/main" \
        "-Ddayun.verify=$mode" "-Ddayun.capture=$mode" net.neoforged.devlaunch.Main \
        "@${base}ProgramArgs.txt" "$@"
}

function finish_trial() {
    local result=$?
    # Only stop processes launched by this invocation if a sibling failed early.
    for pid in $(jobs -pr); do kill "$pid" 2>/dev/null || true; done
    grep -hE 'DAYUN (FLEET|SERVER|CLIENT)' "$trial/"*.log || true
    if grep -qE 'DAYUN (FLEET|SERVER|CLIENT) .*FAIL' "$trial/"*.log; then result=1; fi
    exit "$result"
}

function wait_for_server() {
    local log=$1 marker=$2
    for i in {1..90}; do
        if [[ -f $log ]] && grep -qF "$marker" "$log"; then return 0; fi
        if ! kill -0 "$server" 2>/dev/null; then break; fi
        sleep 1
    done
    echo "Server did not reach '$marker' in $log" >&2
    if [[ -f $log ]]; then tail -25 "$log" >&2; fi
    return 1
}

trap finish_trial EXIT
fps=42
if [[ $mode == solo || $mode == creative || $mode == terrain ]]; then
    (run_game client Driver 1800 --width 1440 --height 810) >"$trial/Driver.log" 2>&1
    if [[ $mode == solo || $mode == terrain ]]; then
        grep -q "PASS $mode" "$trial/Driver.log"
    else
        grep -q 'captured creative-tab' "$trial/Driver.log"
    fi
    exit 0
fi

port=$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1])')
mkdir "$trial/Server"
cat >"$trial/Server/server.properties" <<EOF
server-ip=127.0.0.1
server-port=$port
online-mode=false
enforce-secure-profile=false
view-distance=6
simulation-distance=6
spawn-protection=0
generate-structures=false
gamemode=creative
level-type=minecraft:flat
generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}
level-seed=320
difficulty=peaceful
spawn-animals=false
spawn-monsters=false
spawn-npcs=false
max-players=2
EOF
run_game server Server 1280 >"$trial/Server.log" 2>&1 &
server=$!
wait_for_server "$trial/Server.log" 'Done ('
join=(--quickPlayMultiplayer "127.0.0.1:$port")
if [[ $mode == fleet ]]; then
    fps=120
    (run_game client Observer 1600 --username Observer "${join[@]}" --width 960 --height 540) >"$trial/Observer.log" 2>&1
    wait "$server"
    grep -q 'DAYUN FLEET PASS server' "$trial/Server.log"
    grep -q 'DAYUN FLEET PASS client' "$trial/Observer.log"
else
    run_game client Driver 1408 --username Driver "${join[@]}" --width 960 --height 540 >"$trial/Driver.log" 2>&1 &
    driver=$!
    run_game client Guest 1152 --username Guest "${join[@]}" --width 720 --height 420 >"$trial/Guest.log" 2>&1 &
    guest=$!
    wait "$driver"; wait "$guest"; wait "$server"
    grep -q 'PASS parked' "$trial/Server.log"
    grep -q 'PASS shared trip' "$trial/Server.log"
    grep -q 'PASS truck stayed' "$trial/Server.log"
    grep -q 'observed stop, driver=false' "$trial/Guest.log"
    grep -q 'PASS chunk reload 162 crates' "$trial/Server.log"
    mode=return
    run_game server Server 1280 >"$trial/Restart.log" 2>&1 &
    server=$!
    wait_for_server "$trial/Restart.log" 'PASS restart 162 crates'
    before=$(sed -n 's/^.*PASS truck stayed .*owner=/owner=/p' "$trial/Server.log")
    after=$(sed -n 's/^.*PASS restart .*owner=/owner=/p' "$trial/Restart.log")
    [[ -n "$before" && "$before" == "$after" ]]
    (run_game client Return 1408 --username Driver "${join[@]}" --width 960 --height 540) >"$trial/Return.log" 2>&1
    wait "$server"
    grep -q 'PASS rejoin 162 crates' "$trial/Return.log"
    grep -q 'PASS owner returned' "$trial/Restart.log"
    grep -q 'PASS advancements survived restart' "$trial/Restart.log"
    grep -q 'PASS last slot credit' "$trial/Restart.log"
fi
