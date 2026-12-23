"""Run against the three free seats in a dedicated local cinema database."""
import json
import os
import subprocess
import time
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from pathlib import Path
from threading import Barrier
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "build/libs/cinema-tickets.jar"
PORT = 18080
BASE = f"http://127.0.0.1:{PORT}"


def call(method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = Request(BASE + path, data=data, method=method,
                      headers={"Content-Type": "application/json"})
    try:
        response = urlopen(request, timeout=15)
    except HTTPError as error:
        response = error
    with response:
        return response.status, response.headers, json.load(response)


def expect(response, status, problem=None):
    code, headers, body = response
    if code != status:
        raise AssertionError(f"Expected {status}, got {code}: {body}")
    if problem:
        assert headers.get_content_type() == "application/problem+json"
        assert body["type"] == "/problems/" + problem and body["status"] == status
        assert {"title", "detail", "instance"} <= body.keys()
    return body


@contextmanager
def application():
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin" / "java") if java_home else "java"
    args = [java, "-jar", str(JAR), f"--server.port={PORT}", "--server.address=127.0.0.1"]
    with subprocess.Popen(args, cwd=ROOT) as process:
        try:
            for _ in range(120):
                if process.poll() is not None:
                    raise RuntimeError(f"Application exited with code {process.returncode}")
                try:
                    expect(call("GET", "/tickets?limit=1"), 200)
                    break
                except (URLError, ConnectionError):
                    time.sleep(0.5)
            else:
                raise TimeoutError("Application did not start")
            yield
        finally:
            process.terminate()
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                process.kill()


def buy(seat, email):
    return call("POST", "/tickets", {"screeningId": 1, "seatNumber": seat, "customerEmail": email})


def created(response, seat):
    ticket = expect(response, 201)
    assert response[1]["Location"] == f"/tickets/{ticket['id']}"
    assert (ticket["screeningId"], ticket["seatNumber"], ticket["status"]) == (1, seat, "ACTIVE")
    return ticket


def refund(ticket):
    return call("POST", f"/tickets/{ticket['id']}/refunds")


def race():
    gate = Barrier(2)

    def contender(email):
        gate.wait(timeout=10)
        return buy("A3", email)

    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(contender, ["one@example.com", "two@example.com"]))
    assert sorted(result[0] for result in results) == [201, 409], results
    winner = created(next(result for result in results if result[0] == 201), "A3")
    expect(next(result for result in results if result[0] == 409), 409, "seat-already-sold")

    matches = []
    params = {"status": "ACTIVE", "limit": 1}
    while True:
        page = expect(call("GET", "/tickets?" + urlencode(params)), 200)
        matches.extend(t for t in page["items"] if (t["screeningId"], t["seatNumber"]) == (1, "A3"))
        cursor = page["nextAfter"]
        if cursor is None:
            break
        assert cursor > params.get("after", 0)
        params["after"] = cursor
    assert matches == [winner]
    expect(refund(winner), 200)


def main():
    if not JAR.is_file():
        raise SystemExit("Build the jar with gradlew bootJar first.")
    with application():
        first = created(buy("A1", "first@example.com"), "A1")
        path = f"/tickets/{first['id']}"
        assert expect(call("GET", path), 200) == first
        returned = expect(refund(first), 200)
        assert returned == dict(first, status="REFUNDED")
        expect(refund(first), 409, "ticket-already-refunded")
        assert expect(call("GET", path), 200) == returned
        replacement = created(buy("A1", "next@example.com"), "A1")
        assert replacement["id"] != first["id"]
        expect(refund(replacement), 200)
        print("PASS purchase, refund and resale", flush=True)
        persistent = created(buy("A2", "restart@example.com"), "A2")
    with application():
        assert expect(call("GET", f"/tickets/{persistent['id']}"), 200) == persistent
        print("PASS persistence across application restart", flush=True)
        race()
        expect(refund(persistent), 200)
        print("PASS concurrent purchase", flush=True)


if __name__ == "__main__":
    main()
