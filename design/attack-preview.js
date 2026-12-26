// Design calculator, not a network protocol. All actions run on an integer game tick.
function rehearse(route, initial) {
    let points = initial, resume = 20, ready = 0;
    const actions = [];
    const events = [...route.steps, [route.out, "V", route.water ? "水下闪避" : "翻滚", 30]];
    for (const [tick, input, move, cost] of events) {
        const now = Math.min(100, points + Math.max(0, tick - resume));
        const movement = input === "V";
        const need = Math.max(0, cost - now);
        const retry = Math.max(tick, movement ? ready : tick, need ? Math.max(resume, tick) + need : tick);
        const valid = retry === tick;
        if (valid && cost) {
            points = now - cost;
            resume = tick + 20;
            if (movement) ready = tick + (route.water ? 10 : 12);
        }
        actions.push({tick,input,move,cost,before:now,after:valid ? now-cost : now,valid,need,retry});
        if (!valid) break;
    }
    return actions;
}
