#!/usr/bin/env bash
#
# Compila la UI, empaqueta el backend y arranca el servidor.
# Uso:  ./run.sh [puerto]     (por defecto 8090)
#
set -euo pipefail

PORT="${1:-8090}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Es necesario contar con fnm y sdkman
set +u
[ -s "$HOME/.sdkman/bin/sdkman-init.sh" ] && source "$HOME/.sdkman/bin/sdkman-init.sh"
command -v fnm >/dev/null 2>&1 && eval "$(fnm env)"
set -u

echo "==> Compilando la UI (frontend/dist)"
cd "$ROOT/frontend"
[ -d node_modules ] || npm install
npm run build

echo
echo "==> Empaquetando el backend"
cd "$ROOT/backend"
mvn -q -B package

echo
echo "==> Arrancando el servidor en el puerto $PORT"
exec java -jar target/chat-sockets.jar "$PORT" "$ROOT/frontend/dist"
