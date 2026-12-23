import json, sys, time, urllib.request, urllib.error
sys.path.insert(0, "/opt/muse/skills/custom-connector-setup/bin")
from dynamic_credentials import add_surrogate_to_request

def call(url):
    req = urllib.request.Request(url, headers={"Accept": "application/vnd.github+json"})
    add_surrogate_to_request(req, "custom.github", allowed_hosts=["api.github.com"])
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())

for i in range(40):
    d = call("https://api.github.com/repos/grank473/xiaoren-app/actions/runs?per_page=1")
    runs = d.get("workflow_runs") or []
    if runs:
        r = runs[0]
        print(r["status"], r.get("conclusion"), r["id"], flush=True)
        if r["status"] == "completed":
            break
    time.sleep(15)
