#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
bash "$project_root/scripts/build.sh"
cd "$project_root"
rm -rf -- "$project_root/build/checks"
find "$project_root/build" -maxdepth 1 -type f -name 'onboarding-*.png' -delete
mkdir -p build/checks
find checks -name '*.java' -print > build/check-sources.list
find ../game -maxdepth 1 -type f -name '*Test.java' -print \
    | sort >> build/check-sources.list
javac --release 21 -encoding UTF-8 -Xlint:all -cp build/classes -d build/checks @build/check-sources.list
check_classpath="build/classes:build/checks"
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) check_classpath="build/classes;build/checks" ;;
esac

run_check() {
    java -Djava.awt.headless=true -cp "$check_classpath" "$1"
}

run_check brainclassroom.frontend.FrontendCheck
run_check brainclassroom.frontend.MathLogicUiCheck
run_check brainclassroom.onboarding.StarterAssessmentCheck
run_check brainclassroom.frontend.OnboardingCheck
run_check brainclassroom.frontend.UserIntegrationCheck
while IFS= read -r test_source; do
    test_class="$(basename "$test_source" .java)"
    run_check "brainclassroom.game.$test_class"
done < <(find ../game -maxdepth 1 -type f -name '*Test.java' -print | sort)
