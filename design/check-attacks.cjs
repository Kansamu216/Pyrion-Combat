// Offline checks for the proposal only. No game client, mod or world is loaded.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const data = require("./attack-combos.json");
const rehearse = vm.runInNewContext(fs.readFileSync(path.join(__dirname,"attack-preview.js"), "utf8") + ";rehearse");
const expected = [[78,86],[64,80],[50,84],[86,80],[76,86]];
let checks = 0;
for (const [w,weapon] of data.entries()) {
    assert.equal(weapon.moves.length, 2);
    for (const [i,route] of weapon.moves.entries()) {
        const ticks = route.steps.map(s=>s[0]);
        assert.equal(ticks[0],0);
        assert.ok(ticks.every((t,j)=>!j||t>ticks[j-1]));
        assert.ok(route.hit >= ticks.at(-1) && route.hit <= route.out);
        const result = rehearse(route,100);
        assert.equal(result.at(-1).before,expected[w][i]);
        assert.equal(result.at(-1).after,expected[w][i]-30);
        assert.equal(result.length,route.steps.length+1);
        for (let start=0;start<=100;start++) {
            // Independent tick-by-tick reference for the shared stamina pool.
            let value=start, last=0, tick=0;
            for (const a of rehearse(route,start)) {
                while (tick < a.tick) if (++tick-last>20) value=Math.min(100,value+1);
                assert.equal(a.before,value);
                assert.equal(a.valid,value>=a.cost);
                if (a.valid && a.cost) { value -= a.cost; last=tick; }
                if (!a.valid) {
                    while (value < a.cost) if (++tick-last>20) value++;
                    assert.equal(tick,a.retry);
                    assert.equal(a.after,a.before);
                } else assert.equal(value,a.after);
            }
            checks++;
        }
    }
}
assert.equal(rehearse(data[0].moves[0],45).at(-1).need,3);
assert.equal(rehearse(data[0].moves[1],45).at(-1).after,1);
assert.equal(rehearse(data[2].moves[0],49).at(-1).need,1);
assert.equal(rehearse(data[2].moves[0],50)[1].after,0);
console.log(checks+" route / starting-stamina cases passed");
