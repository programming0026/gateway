#!/usr/bin/env bash
# Starts, stops or shows the state of the whole gateway platform with one command (Git Bash, Linux, macOS).
#
#   ./start-all.sh            start everything
#   ./start-all.sh --build    rebuild the images and start everything
#   ./start-all.sh --sample   also load the development sample data
#   ./start-all.sh --status   show what is running
#   ./start-all.sh --stop     stop everything (the data is kept)
#
# Order: MySQL + Redis, the database changes (Liquibase, project sbj-gateway-db), the gateway, then
# sbj-admin-gateway, sbj-gateway-security and the web console. Docker has to be running (this script does not start it).

set -u
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TIMEOUT="${TIMEOUT_SECONDS:-240}"
BUILD=""
CONTEXTS="schema"
ACTION="start"

for arg in "$@"; do
  case "$arg" in
    --build)  BUILD="--build" ;;
    --sample) CONTEXTS="schema,sample" ;;
    --stop)   ACTION="stop" ;;
    --status) ACTION="status" ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg (use --build, --sample, --status or --stop)"; exit 2 ;;
  esac
done

# Project folder and its containers; the first one creates the network and the database the others use
STACK_DIRS=(sbj-gateway sbj-admin-gateway sbj-gateway-security angular-gateway)
FIRST_CONTAINERS=(sbj-gateway-mysql sbj-gateway-redis sbj-gateway)
OTHER_CONTAINERS=(sbj-admin-gateway sbj-gateway-security angular-gateway)

step() { printf '==> %s\n' "$1"; }
ok()   { printf '    %s\n' "$1"; }
bad()  { printf '    ERROR: %s\n' "$1" >&2; }

state_of() {
  local state
  state="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$1" 2>/dev/null)" || state=""
  echo "${state:-missing}"
}

# Every compose project reads the same settings file of the root folder (see .env.example)
compose() { (cd "$ROOT/$1" && shift && docker compose --env-file "$ROOT/.env" "$@"); }

wait_healthy() {
  local deadline=$((SECONDS + TIMEOUT)) pending=("$@") still name state
  while [ "${#pending[@]}" -gt 0 ] && [ "$SECONDS" -lt "$deadline" ]; do
    still=()
    for name in "${pending[@]}"; do
      state="$(state_of "$name")"
      case "$state" in
        healthy|running) ok "$name is $state" ;;
        exited|dead|unhealthy)
          bad "$name is $state"
          docker logs --tail 25 "$name" 2>&1 | sed 's/^/      /'
          return 1 ;;
        *) still+=("$name") ;;
      esac
    done
    pending=("${still[@]+"${still[@]}"}")
    [ "${#pending[@]}" -gt 0 ] && sleep 3
  done
  if [ "${#pending[@]}" -gt 0 ]; then
    bad "Timed out waiting for: ${pending[*]}"
    return 1
  fi
}

show_status() {
  step "Containers"
  local name
  for name in "${FIRST_CONTAINERS[@]}" "${OTHER_CONTAINERS[@]}"; do
    printf '    %-24s %s\n' "$name" "$(state_of "$name")"
  done
}

if ! docker info >/dev/null 2>&1; then
  bad 'Docker is not running. Start Docker Desktop, wait until the engine is running, and run this again.'
  exit 1
fi

if [ "$ACTION" != "status" ] && [ ! -f "$ROOT/.env" ]; then
  bad 'There is no .env file. Create it and set the passwords:  cp .env.example .env'
  exit 1
fi

case "$ACTION" in
  status) show_status; exit 0 ;;
  stop)
    step "Stopping (the data is kept)"
    for ((i=${#STACK_DIRS[@]}-1; i>=0; i--)); do
      echo "    ${STACK_DIRS[$i]}"
      compose "${STACK_DIRS[$i]}" stop >/dev/null 2>&1
    done
    show_status; exit 0 ;;
esac

step "Starting MySQL and Redis"
compose sbj-gateway up -d mysql redis || { bad 'MySQL and Redis could not be started.'; exit 1; }
wait_healthy sbj-gateway-mysql sbj-gateway-redis || exit 1

# The tables are created (and later changed) by Liquibase; it applies only what is pending
step "Applying the database changes (Liquibase, contexts: $CONTEXTS)"
LIQUIBASE_CONTEXTS="$CONTEXTS" compose sbj-gateway-db run --rm -T liquibase   || { bad 'The database changes failed (see the output above).'; exit 1; }

step "Starting the gateway${BUILD:+ (building the image)}"
compose sbj-gateway up -d $BUILD || { bad 'The gateway could not be started.'; exit 1; }
wait_healthy sbj-gateway || exit 1

step "Starting the administration API, the security server and the web console"
for dir in sbj-admin-gateway sbj-gateway-security angular-gateway; do
  compose "$dir" up -d $BUILD || { bad "$dir could not be started."; exit 1; }
done
wait_healthy "${OTHER_CONTAINERS[@]}" || exit 1

cat <<'EOF'

Ready:
    Web console            http://localhost:4200      (ADMIN_USER / ADMIN_PASSWORD of your .env)
    Gateway                http://localhost:8080
    Admin API + Swagger    http://localhost:9090/swagger-ui.html
    Security server        http://localhost:9091/swagger-ui.html

    The passwords are the ones of your .env file (it is not committed: see .env.example).
EOF
