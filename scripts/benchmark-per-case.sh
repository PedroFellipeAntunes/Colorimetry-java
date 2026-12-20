#!/usr/bin/env bash
# Runs every case of a benchmark program in its own JVM (one mvn exec:java
# per case), so the order of the cases cannot change their timings.
#
# Run it from the root of the tree to measure (the repository or a worktree
# of another version that has the benchmark files):
#
#   scripts/benchmark-per-case.sh ConversionBenchmarkTest [iterations] [repetitions]
#   scripts/benchmark-per-case.sh ColorOperationBenchmarkTest [iterations] [repetitions]
#
# Defaults: 1000000 iterations, 5 repetitions. Needs only bash and Maven.
set -euo pipefail

if [ "$#" -lt 1 ]; then
    echo "usage: $0 <ConversionBenchmarkTest|ColorOperationBenchmarkTest> [iterations] [repetitions]" >&2
    exit 1
fi

main="colorimetry_test.$1"
iterations="${2:-1000000}"
repetitions="${3:-5}"

mvn -q test-compile

mvn -q exec:java -Dexec.mainClass="$main" -Dexec.args="--list" | while IFS= read -r name; do
    # "=" selects the case whose name is exactly this one
    mvn -q exec:java -Dexec.mainClass="$main" -Dexec.args="$iterations \"=$name\" $repetitions" | grep 'ns/op'
done
