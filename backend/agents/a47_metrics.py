"""Aggregate fixed public cases, including unsuccessful first proposals."""
import json
from pathlib import Path


def metrics(rows):
    for mode in ("A","B","ours","extra"):
        group=[r for r in rows if (r["mode"] if r["case"] in "AB" else "extra")==mode]
        if not group:
            continue
        calls=[a for r in group for a in r["trace"] if "node" in a]
        first=[a for a in calls if a["attempt"]==0]
        final=[next(a for a in reversed(r["trace"]) if a.get("node")==node)
               for r in group for node in ("opening","line")]
        errors=[e for a in final for e in a["errors"]]
        hits=0
        for row,a in zip(group,final[::2]):
            terms={"A":["金钗","相识"],"B":["伞","重逢"],"H":["金钗","相识"],"C":["暂不","暂缓"],
                   "D":["转达","传话"],"E":["送达","安慰"],"F":["拒绝","未作","未辨"]}[row["case"]]
            hits+=int(not a["errors"] and any(x in a["raw"] for x in terms))
        print(mode,dict(n=len(group),calls=len(calls),ms=sum(a["ms"] or 0 for a in calls),
            tokens=sum((a["usage"] or {}).get("total_tokens",0) for a in calls),
            first_fail=sum(bool(a["errors"]) for a in first),
            repaired=sum(bool(a["errors"]) and not b["errors"] for a,b in zip(first,final)),
            consistent=sum(not a["errors"] for a in final),hits=hits,
            retried=sum(a["attempt"]>0 for a in final),errors=errors))


if __name__=="__main__":
    metrics(json.loads(Path("docs/A4-7B-live.json").read_text(encoding="utf8")))
