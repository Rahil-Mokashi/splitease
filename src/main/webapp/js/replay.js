/* =====================================================================
   Settle-up Replay: <settle-replay trace="trace"></settle-replay>
   Shows GET /groups/{id}/settle-trace on a ring of members.
     step 0        = the direct debts behind the bills
     step 1 .. n   = the settle-up plan, one payment at a time
   The disc behind each person is their balance; it shrinks to nothing.
   ===================================================================== */
(function () {
    'use strict';

    var NS = 'http://www.w3.org/2000/svg';
    var W = 600, H = 430, CX = W / 2, CY = H / 2, RING = 126, DOT = 19, GROW = 20, STEP_MS = 2200;

    function el(parent, name, attrs, text) {
        var node = document.createElementNS(NS, name);
        Object.keys(attrs || {}).forEach(function (k) { node.setAttribute(k, attrs[k]); });
        if (text !== undefined) { node.textContent = text; }
        parent.appendChild(node);
        return node;
    }

    angular.module('splitEase').directive('settleReplay', ['$interval', '$filter', function ($interval, $filter) {
        var inr = $filter('inr'), initials = $filter('initials');

        return {
            restrict: 'E',
            scope: { trace: '<' },
            templateUrl: 'views/replay.html',
            link: function (scope, element) {
                var timer = null, nodes, plan, svg;
                scope.step = 0;
                scope.reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

                /* ---------- words ---------- */
                function after(name, net) {
                    if (!net) { return name + ' is settled.'; }
                    return name + (net > 0 ? ' still gets back ' : ' still owes ') + inr(net) + '.';
                }
                function sentence(s) {
                    var p = s.payment;
                    return p.fromName + ' pays ' + p.toName + ' ' + inr(p.amount) + '. '
                        + after(p.fromName, s.fromNetAfter) + ' ' + after(p.toName, s.toNetAfter);
                }
                function describe() {
                    var t = scope.trace, n = t.steps.length;
                    if (scope.step === 0) {
                        return 'From the bills alone, ' + t.before.length + (t.before.length === 1 ? ' person-to-person debt is' : ' person-to-person debts are')
                            + ' open. Only the balances matter, so ' + n + (n === 1 ? ' payment clears' : ' payments clear') + ' them all.';
                    }
                    return t.sentences[scope.step - 1] + (scope.step === n ? ' Everyone is at zero.' : '');
                }

                /* ---------- drawing ---------- */
                function place(t) {
                    var maxNet = 0;
                    // people of one circle sit next to each other; people with nothing to settle come last
                    var order = t.members.slice().sort(function (a, b) { return (a.circle || 99) - (b.circle || 99); });
                    order.forEach(function (m) { maxNet = Math.max(maxNet, Math.abs(m.net)); });
                    nodes = {};
                    order.forEach(function (m, i) {
                        var a = 2 * Math.PI * i / order.length - Math.PI / 2;
                        nodes[m.userId] = { m: m, a: a, x: CX + RING * Math.cos(a), y: CY + RING * Math.sin(a), max: maxNet };
                    });
                }

                // area, not radius, grows with the balance
                function discRadius(v, max) { return DOT + 3 + GROW * Math.sqrt(Math.abs(v) / max); }

                function arrow(layer, p, cls) {
                    var a = nodes[p.fromUser], b = nodes[p.toUser];
                    // bend towards the middle so that arrows between neighbours stay visible
                    var mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2;
                    var qx = mx + (CX - mx) * 0.35, qy = my + (CY - my) * 0.35;
                    if (Math.hypot(mx - CX, my - CY) < 8) { qx += (b.y - a.y) * 0.12; qy -= (b.x - a.x) * 0.12; }
                    function trim(n, gap) {
                        var d = Math.hypot(qx - n.x, qy - n.y) || 1;
                        return [n.x + (qx - n.x) / d * gap, n.y + (qy - n.y) / d * gap];
                    }
                    var s = trim(a, DOT + 5), e = trim(b, DOT + 11);
                    var g = el(layer, 'g', { 'class': cls });
                    el(g, 'path', { d: 'M' + s + ' Q' + qx + ' ' + qy + ' ' + e, pathLength: 1, 'class': 'line' });
                    var ang = Math.atan2(e[1] - qy, e[0] - qx) * 180 / Math.PI;
                    el(g, 'path', { d: 'M-7 -5 L4 0 L-7 5 Z', 'class': 'head', transform: 'translate(' + e + ') rotate(' + ang + ')' });
                    return { x: (s[0] + 2 * qx + e[0]) / 4, y: (s[1] + 2 * qy + e[1]) / 4 };
                }

                function build() {
                    svg = element[0].querySelector('svg');
                    while (svg.firstChild) { svg.removeChild(svg.firstChild); }
                    var crowded = Object.keys(nodes).length > 12;
                    plan = { discs: el(svg, 'g'), arrows: el(svg, 'g'), people: el(svg, 'g'), amounts: {}, disc: {} };
                    Object.keys(nodes).forEach(function (id) {
                        var n = nodes[id], cos = Math.cos(n.a), sin = Math.sin(n.a);
                        plan.disc[id] = el(plan.discs, 'circle', { cx: n.x, cy: n.y, r: 0 });
                        var g = el(plan.people, 'g', {});
                        el(g, 'circle', { cx: n.x, cy: n.y, r: DOT, 'class': 'person ' + (scope.trace.circleCount > 1 ? 'c' + (n.m.circle ? (n.m.circle - 1) % 4 + 1 : 0) : 'p' + n.m.userId % 6) });
                        el(g, 'text', { x: n.x, y: n.y + 4, 'class': 'ini' }, initials(n.m.userName));
                        if (crowded) { return; }
                        var side = Math.abs(cos) < 0.3 ? 'middle' : (cos > 0 ? 'start' : 'end');
                        // just outside the opening (largest) disc
                        var out = (n.m.net ? discRadius(n.m.net, n.max) : DOT) + 8;
                        var lx = side === 'middle' ? n.x : n.x + cos * out + (cos > 0 ? 9 : -9);
                        var ly = side === 'middle' ? n.y + (sin < 0 ? -out - 21 : out + 14) : n.y + sin * out - 2;
                        el(g, 'text', { x: lx, y: ly, 'text-anchor': side, 'class': 'name' }, n.m.userName.split(' ')[0]);
                        plan.amounts[id] = el(g, 'text', { x: lx, y: ly + 21, 'text-anchor': side });
                    });
                }

                function draw() {
                    var t = scope.trace, net = {}, now = null;
                    t.members.forEach(function (m) { net[m.userId] = m.net; });
                    while (plan.arrows.firstChild) { plan.arrows.removeChild(plan.arrows.firstChild); }
                    if (scope.step === 0) {
                        t.before.forEach(function (p) { arrow(plan.arrows, p, 'arrow before'); });
                    }
                    t.steps.slice(0, scope.step).forEach(function (s, i) {
                        net[s.payment.fromUser] = s.fromNetAfter;
                        net[s.payment.toUser] = s.toNetAfter;
                        var last = i === scope.step - 1;
                        var mid = arrow(plan.arrows, s.payment, 'arrow ' + (last ? 'now' : 'done'));
                        if (last) { now = { at: mid, text: inr(s.payment.amount) }; }
                    });
                    if (now) {
                        var w = now.text.length * 7.6 + 18, g = el(plan.arrows, 'g', { 'class': 'pill' });
                        el(g, 'rect', { x: now.at.x - w / 2, y: now.at.y - 13, width: w, height: 26, rx: 13 });
                        el(g, 'text', { x: now.at.x, y: now.at.y + 4.5 }, now.text);
                    }
                    Object.keys(nodes).forEach(function (id) {
                        var v = net[id], n = nodes[id];
                        var r = v ? discRadius(v, n.max) : 0;
                        plan.disc[id].style.r = r + 'px';
                        plan.disc[id].setAttribute('r', r);
                        plan.disc[id].setAttribute('class', 'disc ' + (v > 0 ? 'pos' : v < 0 ? 'neg' : (n.m.net > 0 ? 'pos' : 'neg')));
                        if (plan.amounts[id]) {
                            plan.amounts[id].textContent = v ? (v > 0 ? '+' : '\u2212') + inr(v) : 'settled';
                            plan.amounts[id].setAttribute('class', 'bal-text ' + (v > 0 ? 'pos' : v < 0 ? 'neg' : 'zero'));
                        }
                    });
                    scope.sentence = describe();
                    svg.setAttribute('aria-label', 'Step ' + scope.step + ' of ' + t.steps.length + '. ' + scope.sentence);
                }

                /* ---------- controls ---------- */
                function stop() { if (timer) { $interval.cancel(timer); timer = null; } scope.playing = false; }
                function show(i) { scope.step = i; draw(); }

                scope.go = function (i) { stop(); show(Math.max(0, Math.min(scope.trace.steps.length, i))); };
                scope.play = function () {
                    if (scope.playing) { stop(); return; }
                    show(scope.step >= scope.trace.steps.length ? 0 : scope.step + 1);
                    scope.playing = scope.step < scope.trace.steps.length;
                    if (!scope.playing) { return; }
                    timer = $interval(function () {
                        show(scope.step + 1);
                        if (scope.step >= scope.trace.steps.length) { stop(); }
                    }, STEP_MS);
                };

                scope.$watch('trace', function (t) {
                    stop();
                    if (!t || !t.steps.length) { return; }
                    t.sentences = t.steps.map(sentence);
                    place(t);
                    scope.crowded = t.members.length > 12;
                    build();
                    show(0);
                });
                scope.$on('$destroy', stop);
            }
        };
    }]);
})();
