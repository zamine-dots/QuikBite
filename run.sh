#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

port=${1:-8100}
if [[ ! $port =~ ^[1-9][0-9]{0,4}$ ]] || (( port < 1024 || port > 65529 )); then
    printf 'Choose a gateway port from 1024 to 65529.\n' >&2
    exit 2
fi

mkdir -p build/classes
find src/main/java -name '*.java' | sort > build/sources.txt
javac --release 17 -encoding UTF-8 -d build/classes @build/sources.txt

pids=()
stop_services() {
    for pid in "${pids[@]}"; do kill "$pid" 2>/dev/null || true; done
    wait || true
}
trap stop_services EXIT
trap 'exit 0' INT TERM

for service in users.UserServer catalog.CatalogServer bank.BankServer payment.PaymentServer \
    delivery.DeliveryServer orders.OrderServer gateway.GatewayServer; do
    java "-Dquickbite.port=$port" -cp build/classes "quickbite.$service" &
    pids+=("$!")
done
wait
