"""Validate the published examples and cross-field rules without starting a server."""

import json
import re
from pathlib import Path

import yaml
from jsonschema import FormatChecker
from openapi_schema_validator import OAS30Validator
from openapi_spec_validator import validate

HERE = Path(__file__).resolve().parent
SPEC = yaml.safe_load((HERE / "openapi.yaml").read_text(encoding="utf-8"))
WHEN = "2026-12-18T08:30:00Z"


def check_schema(name, valid, invalid):
    """Keep the complete OpenAPI document as the root for local references."""
    validator = OAS30Validator(SPEC, format_checker=FormatChecker()).evolve(
        schema=SPEC["components"]["schemas"][name]
    )
    for sample in valid:
        validator.validate(sample)
    for sample in invalid:
        if validator.is_valid(sample):
            raise ValueError(f"{name} accepted an inconsistent response: {sample!r}")
    return len(valid), len(invalid)


def response_cases():
    a = dict(applicationId=301, recruitmentId=42, applicantNickname="丙",
             status="PENDING", createdAt=WHEN)
    yield ("Application",
           [a, dict(a, status="APPROVED", decidedAt=WHEN)],
           [dict(a, decidedAt=WHEN), dict(a, status="APPROVED")])

    r = dict(id=42, ownerNickname="甲", title="数学复习", category="自习",
             campus="嘉定", description="互相提问", deadline="2026-12-23T15:59:00Z",
             status="OPEN", memberCount=2, capacity=3, remaining=1)
    yield ("Recruitment",
           [r, dict(r, status="FULL", memberCount=3, remaining=0),
            dict(r, status="ENDED", endReason="计划有变", endedAt=WHEN)],
           [dict(r, status="FULL"), dict(r, status="ENDED"),
            dict(r, endedAt=WHEN), dict(r, remaining=0)])

    h = dict(id=2, title="求助", status="RESOLVED", replyCount=0)
    yield ("HelpProgress",
           [h, dict(h, replyCount=2, lastReplyAt=WHEN),
            dict(h, replyCount=2, lastReplyAt=WHEN, status="RESPONDED")],
           [dict(h, lastReplyAt=WHEN), dict(h, replyCount=2)])

    f = dict(id=2, reason="调整", note="地点有变", nickname="甲",
             submittedAt=WHEN, status="PENDING")
    review = dict(result="INVALID", publicBasis="新公告", reviewedAt=WHEN)
    yield ("Feedback",
           [f, dict(f, status="INVALID", review=review),
            dict(f, status="UNVERIFIED", review=dict(review, result="UNVERIFIED"))],
           [dict(f, review=review), dict(f, status="INVALID"),
            dict(f, status="UNVERIFIED", review=review)])

    votes = dict(helpfulCount=9, featured=False, markedByMe=True)
    card = dict(id=1, title="指南", course="高数", department="数学",
                experienceType="选课规则", authorNickname="甲", term="秋",
                publishedAt=WHEN, **votes)
    detail = dict(card, body="正文", freshness="SELF", feedback=[])
    author = dict(kind="SELF", checkedAt=WHEN, validUntil="2027-03-18T08:30:00Z")
    official = dict(kind="OFFICIAL", checkedAt=WHEN, documentNo="TEST-001",
                    validUntil="2027-06-16T08:30:00Z")
    yield ("ExperienceDetail",
           [dict(detail, verification=author),
            dict(detail, freshness="OFFICIAL", verification=official),
            dict(detail, freshness="INVALID")],
           [dict(detail, verification=official),
            dict(detail, verification=author, freshness="OFFICIAL")])

    for name, item in [("VoteResult", dict(votes, alreadyMarked=False)),
                       ("ExperienceCard", card),
                       ("ExperienceDetail", dict(detail, verification=author))]:
        yield (name, [item, dict(item, helpfulCount=10, featured=True)],
               [dict(item, featured=True), dict(item, helpfulCount=10)])

    closed = dict(reportId=5, status="CLOSED", resolution="CONFIRMED_HIDDEN",
                  publicReason="成立", closedAt=WHEN, handlerId=1)
    yield ("ReportResult",
           [closed, dict(closed, resolution="LINKED", actionId=3),
            dict(closed, resolution="HIDE", actionId=3)],
           [dict(closed, actionId=1), dict(closed, resolution="LINKED"),
            dict(closed, resolution="HIDE")])


def check_examples():
    operations = {item["operationId"]: item for path in SPEC["paths"].values()
                  for item in path.values() if "operationId" in item}
    submit = operations["applyToRecruitment"]
    approve = operations["approveApplication"]
    examples = []
    validator = OAS30Validator(SPEC, format_checker=FormatChecker())
    for part in [submit["requestBody"], submit["responses"]["201"],
                 approve["responses"]["200"], approve["responses"]["409"]]:
        media = part["content"]["application/json"]
        validator.evolve(schema=media["schema"]).validate(media["example"])
        examples.append(media["example"])
    for path in [HERE / "README.md", HERE.parent / "design" / "briefing.md"]:
        blocks = re.findall(r"```json\s*(.*?)```", path.read_text(encoding="utf-8"), re.S)
        if [json.loads(text) for text in blocks] != examples:
            raise ValueError(f"Published examples differ from OpenAPI in {path.name}")
    return len(examples)


if __name__ == "__main__":
    validate(SPEC)
    examples = check_examples()
    counts = [check_schema(*case) for case in response_cases()]
    print(f"OpenAPI OK, {examples} matching classroom examples, "
          f"{sum(c[0] for c in counts)} valid responses accepted, "
          f"{sum(c[1] for c in counts)} invalid responses rejected.")
