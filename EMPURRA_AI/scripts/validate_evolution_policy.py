import json
from pathlib import Path

policy_path = Path(__file__).resolve().parents[1] / "evolution-policy.json"
policy = json.loads(policy_path.read_text(encoding="utf-8"))

required_false = (
    "allow_direct_push_to_main",
    "allow_auto_merge",
    "allow_auto_release",
    "allow_auto_install",
    "allow_self_change_of_policy",
)
for key in required_false:
    if policy.get(key) is not False:
        raise SystemExit(f"Unsafe evolution policy: {key} must remain false")

if policy.get("require_owner_approval_for_install") is not True:
    raise SystemExit("Unsafe evolution policy: owner approval is required")
if policy.get("run_candidates_without_production_secrets") is not True:
    raise SystemExit("Unsafe evolution policy: candidate runs must not receive production secrets")
if policy.get("require_tests") is not True or policy.get("require_baseline_comparison") is not True:
    raise SystemExit("Evolution candidates must pass tests and baseline comparison")

print("EMPURRA EVOLUTION policy checks passed.")
