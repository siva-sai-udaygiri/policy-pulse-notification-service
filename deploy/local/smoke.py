"""Real HTTP/Kafka/GraphQL/S3 workflow smoke test. No third-party Python packages."""
import os
import argparse
import datetime as dt
import json
import pathlib
import time
import urllib.error
import urllib.request
import uuid


def request(url, method="GET", data=None, headers=None, raw=False):
    headers = dict(headers or {})
    access_token = os.environ.get("POLICY_PULSE_ACCESS_TOKEN")
    if access_token:
        headers["Authorization"] = "Bearer " + access_token
    if data is not None and not isinstance(data, bytes):
        data = json.dumps(data).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            body = response.read()
            return body if raw else (json.loads(body) if body else None)
    except urllib.error.HTTPError as error:
        raise RuntimeError(f"{method} {url} returned HTTP {error.code}") from error


def graph(url, query, variables):
    result = request(url, "POST", {"query": query, "variables": variables})
    if result.get("errors"):
        raise RuntimeError("GraphQL failed: " + json.dumps(result["errors"]))
    return result["data"]


def wait_for(check, description, timeout=180):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        try:
            result = check()
            if result:
                return result
        except (OSError, ValueError, RuntimeError) as error:
            last_error = error
        time.sleep(2)
    raise RuntimeError(f"Timed out waiting for {description}: {last_error}")


def run(args):
    policy, billing, customer, notification = args.policy, args.billing, args.customer, args.notification
    wait_for(lambda: request(policy + "/api/health"), "Policy API")
    wait_for(lambda: request(billing + "/api/payments?policyId=1") is not None, "Billing API")
    wait_for(lambda: graph(customer + "/graphql", "{ customers(page:0,size:1) { totalElements } }", {}), "Customer GraphQL")
    wait_for(lambda: request(notification + "/actuator/health"), "Notification API")
    token = uuid.uuid4().hex[:12]
    policy_data = {"policyNumber": "SMOKE-" + token, "holderName": "Smoke Holder",
                   "status": "ACTIVE", "premium": 125.50}
    created = request(policy + "/api/policies", "POST", policy_data)
    policy_id = created["id"]
    profile = graph(customer + "/graphql", """mutation($input: CreateCustomerInput!) {
        createCustomer(input:$input) { id }
    }""", {"input": {"customerNumber": "SMOKE-" + token, "firstName": "Smoke", "lastName": "Holder",
                      "email": "smoke-" + token + "@example.invalid", "phoneNumber": "+15550101337", "status": "ACTIVE"}})
    customer_id = profile["createCustomer"]["id"]
    graph(customer + "/graphql", """mutation($id: ID!, $input: CustomerPreferenceInput!) {
        setCustomerPreferences(customerId:$id,input:$input) { id }
    }""", {"id": customer_id, "input": {"emailNotifications": True, "smsNotifications": True, "preferredLanguage": "ENGLISH"}})
    graph(customer + "/graphql", """mutation($id:ID!, $input:LinkPolicyInput!) {
        linkPolicyToCustomer(customerId:$id,input:$input) { policyId }
    }""", {"id": customer_id, "input": {"policyId": str(policy_id), "relationshipType": "PRIMARY_HOLDER"}})
    policy_data["premium"] = 140.00
    request(policy + f"/api/policies/{policy_id}", "PUT", policy_data)

    document = b"Policy Pulse local smoke document\n"
    boundary = "PolicyPulse" + token
    multipart = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"policy.txt\"\r\n"
                 "Content-Type: text/plain\r\n\r\n").encode() + document + f"\r\n--{boundary}--\r\n".encode()
    request(policy + f"/api/policies/{policy_id}/document", "POST", multipart,
            {"Content-Type": "multipart/form-data; boundary=" + boundary})
    assert request(policy + f"/api/policies/{policy_id}/document", raw=True) == document

    payment_data = {"policyId": policy_id, "amount": 140.00, "dueDate": str(dt.date.today() + dt.timedelta(days=7))}
    idempotency = {"Idempotency-Key": "smoke-" + token}
    payment = request(billing + "/api/payments", "POST", payment_data, idempotency)
    repeated = request(billing + "/api/payments", "POST", payment_data, idempotency)
    assert payment["id"] == repeated["id"], "Billing idempotency key created another payment"
    processed = request(billing + f"/api/payments/{payment['id']}/process", "POST", {"paymentMethodId": "sandbox-smoke"})
    assert processed["status"] == "PAID", "Local gateway did not complete the payment"

    expected = {(kind, channel) for kind in ["policy.updated", "DOCUMENT_UPLOADED", "payment.created", "payment.paid"]
                for channel in ["EMAIL", "SMS"]}

    def delivered():
        rows = request(notification + f"/api/notifications?customerId={customer_id}&size=100")["content"]
        seen = {(row["notificationType"], row["channel"]) for row in rows if row["status"] == "SENT"}
        return rows if expected.issubset(seen) else None

    rows = wait_for(delivered, "eight expected channel deliveries", args.timeout)
    identities = [(row["sourceEventId"], row["customerId"], row["channel"]) for row in rows]
    assert len(identities) == len(set(identities)), "Duplicate logical notifications were created"
    for row in rows:
        assert row["providerMessageId"].startswith("local:"), "Smoke must use simulated delivery"
    result = {"policyId": policy_id, "customerId": customer_id, "paymentId": payment["id"],
              "sentNotifications": len(rows), "expectedTypes": sorted({kind for kind, channel in expected}),
              "notificationIds": [row["id"] for row in rows],
              "checks": ["policy lifecycle -> Kafka -> notification", "S3 document roundtrip -> Kafka -> notification",
                         "payment -> outbox -> Kafka -> notification", "Customer GraphQL recipients/preferences",
                         "Customer REST policy validation", "payment request idempotency", "notification uniqueness"]}
    save_result(result, args.output)


def save_result(result, output):
    print(json.dumps(result, indent=2))
    if output:
        pathlib.Path(output).parent.mkdir(parents=True, exist_ok=True)
        with open(output, "w", encoding="utf-8") as handle:
            json.dump(result, handle, indent=2)


def recovery(args):
    """Run between externally stopping/restarting Notification; never controls Docker."""
    with open(args.baseline, encoding="utf-8") as handle:
        baseline = json.load(handle)
    policy_id, customer_id = baseline["policyId"], baseline["customerId"]
    if args.scenario == "recovery-prepare":
        # Require the intended outage so this cannot accidentally claim recovery coverage.
        try:
            request(args.notification + "/actuator/health/liveness")
        except (OSError, RuntimeError):
            pass
        else:
            raise RuntimeError("Stop only notification-service before recovery-prepare")
        policy = request(args.policy + f"/api/policies/{policy_id}")
        update = {key: policy[key] for key in ["policyNumber", "holderName", "status", "premium"]}
        update["holderName"] = "Recovery Holder " + uuid.uuid4().hex[:12]
        request(args.policy + f"/api/policies/{policy_id}", "PUT", update)
        save_result({"policyId": policy_id, "customerId": customer_id,
                     "holderName": update["holderName"], "queuedWhileNotificationStopped": True}, args.output)
        return

    wait_for(lambda: request(args.notification + "/actuator/health"), "Notification restart", args.timeout)
    baseline_ids = set(baseline["notificationIds"])

    def delivered():
        rows = request(args.notification + f"/api/notifications?customerId={customer_id}&size=100")["content"]
        recovered = [row for row in rows if row["id"] not in baseline_ids]
        if len(recovered) < 2 or any(row["status"] != "SENT" for row in recovered):
            return None
        return rows, recovered

    rows, recovered = wait_for(delivered, "queued policy event delivery after restart", args.timeout)
    assert len(recovered) == 2, "Expected exactly one recovered policy event across two channels"
    assert {row["channel"] for row in recovered} == {"EMAIL", "SMS"}
    assert {row["notificationType"] for row in recovered} == {"policy.updated"}
    assert len({row["sourceEventId"] for row in recovered}) == 1
    identities = [(row["sourceEventId"], row["customerId"], row["channel"]) for row in rows]
    assert len(identities) == len(set(identities)), "Recovery created duplicate logical notifications"
    assert baseline_ids.issubset({row["id"] for row in rows}), "Existing history was lost after restart"
    save_result({"policyId": policy_id, "customerId": customer_id,
                 "recoveredNotifications": len(recovered), "preservedNotifications": len(baseline_ids),
                 "sourceEventId": recovered[0]["sourceEventId"],
                 "checks": ["event produced while Notification stopped", "Kafka backlog consumed after restart",
                            "email and SMS delivered", "existing notification history preserved", "notification uniqueness"]}, args.output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name, port in [("policy", 8080), ("billing", 8081), ("customer", 8082), ("notification", 8083)]:
        parser.add_argument("--" + name, default=f"http://localhost:{port}")
    parser.add_argument("--timeout", type=int, default=180)
    parser.add_argument("--output")
    parser.add_argument("--scenario", choices=["workflow", "recovery-prepare", "recovery-verify"], default="workflow")
    parser.add_argument("--baseline", default="/results/smoke-result.json")
    args = parser.parse_args()
    run(args) if args.scenario == "workflow" else recovery(args)
