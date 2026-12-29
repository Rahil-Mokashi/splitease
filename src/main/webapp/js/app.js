/* =====================================================================
   SplitEase front end
   - AngularJS 1.8 : routing (ngRoute), controllers, services, filters,
                     two-way data binding and form validation
   - jQuery 3.7    : AJAX for dashboard stats, animated counters,
                     toast notifications and the confirm dialog
   js/replay.js adds the <settle-replay> directive to this module
   ===================================================================== */
(function () {
    'use strict';

    var API = 'api';   // relative: works at http://localhost:8080/SplitEase/

    var app = angular.module('splitEase', ['ngRoute']);

    /* ---------------- routes (single-page application) ---------------- */
    app.config(['$routeProvider', function ($routeProvider) {
        $routeProvider
            .when('/', { templateUrl: 'views/dashboard.html', controller: 'DashboardCtrl' })
            .when('/groups/:id', { templateUrl: 'views/group.html', controller: 'GroupCtrl' })
            .when('/people', { templateUrl: 'views/people.html', controller: 'PeopleCtrl' })
            .otherwise({ redirectTo: '/' });
    }]);

    // Links may be ordinary web links or a upi: hand-off; anything else is marked unsafe
    app.config(['$compileProvider', function ($compileProvider) {
        $compileProvider.aHrefSanitizationTrustedUrlList(/^\s*(https?|upi):/);
    }]);

    /* ---------------- filters ---------------- */
    var inrFormat = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 });
    app.filter('inr', function () {
        return function (v) {
            var n = Math.abs(Number(v) || 0);
            return inrFormat.format(n);
        };
    });
    app.filter('initials', function () {
        return function (name) {
            if (!name) { return ''; }
            // use only words that start with a letter: "Goa Trip 2026" -> "GT"
            var p = name.trim().split(/\s+/).filter(function (w) { return /^[A-Za-z]/.test(w); });
            if (!p.length) { return name.trim().charAt(0).toUpperCase(); }
            return (p[0][0] + (p.length > 1 ? p[p.length - 1][0] : '')).toUpperCase();
        };
    });

    /* ---------------- jQuery UI helpers (wrapped as an Angular service) ---------------- */
    app.factory('UI', ['$q', function ($q) {
        return {
            toast: function (msg, kind) {
                var $t = $('<div class="toast"></div>').addClass(kind || 'ok').text(msg);
                $('#toasts').append($t);
                $t.fadeIn(200).delay(kind === 'err' ? 6000 : 3000).fadeOut(400, function () { $t.remove(); });
            },
            confirm: function (title, text, yesLabel) {
                var d = $q.defer(), dialog = $('#confirmModal')[0], ok = false;
                $('#confirmTitle').text(title);
                $('#confirmText').text(text);
                $('#confirmYes').text(yesLabel || 'Delete').off('click').on('click', function () { ok = true; dialog.close(); });
                $('#confirmNo').off('click').on('click', function () { dialog.close(); });
                // "close" also fires for the Escape key
                $(dialog).off('close').on('close', function () { if (ok) { d.resolve(); } else { d.reject(); } });
                dialog.showModal();
                return d.promise;
            }
        };
    }]);

    // <dialog show-when="expr">: open while expr is truthy; Escape sets it back to null
    app.directive('showWhen', ['$parse', '$timeout', function ($parse, $timeout) {
        return function (scope, element, attrs) {
            var dialog = element[0], model = $parse(attrs.showWhen);
            scope.$watch(attrs.showWhen, function (v) {
                if (v && !dialog.open) { dialog.showModal(); }
                if (!v && dialog.open) { dialog.close(); }
            });
            element.on('close', function () { $timeout(function () { if (!dialog.open) { model.assign(scope, null); } }); });
            element.on('click', function (e) { if (e.target === dialog) { dialog.close(); } });    // the backdrop
            scope.$on('$destroy', function () { if (dialog.open) { dialog.close(); } });
        };
    }]);

    // <qr-code text="..." label="..."> drawn as one SVG path (js/lib/qrcode.js)
    app.directive('qrCode', function () {
        return {
            restrict: 'E',
            scope: { text: '<', label: '@' },
            link: function (scope, element) {
                scope.$watch('text', function (text) {
                    element.empty();
                    if (!text) { return; }
                    var qr = window.qrcode(0, 'M'), n, x, y, d = '';
                    qr.addData(text);
                    qr.make();
                    n = qr.getModuleCount();
                    for (y = 0; y < n; y++) {
                        for (x = 0; x < n; x++) { if (qr.isDark(y, x)) { d += 'M' + (x + 4) + ' ' + (y + 4) + 'h1v1h-1z'; } }
                    }
                    var svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
                    svg.setAttribute('viewBox', '0 0 ' + (n + 8) + ' ' + (n + 8));     // 4 modules of quiet zone
                    svg.setAttribute('role', 'img');
                    svg.setAttribute('aria-label', scope.label);
                    svg.setAttribute('shape-rendering', 'crispEdges');
                    var path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
                    path.setAttribute('d', d);
                    svg.appendChild(path);
                    element.append(svg);
                });
            }
        };
    });

    /* ---------------- REST client ($http) ---------------- */
    app.factory('Api', ['$http', function ($http) {
        function data(r) { return r.data; }
        return {
            users: function () { return $http.get(API + '/users').then(data); },
            addUser: function (u) { return $http.post(API + '/users', u).then(data); },
            setUpi: function (id, upiId) { return $http.put(API + '/users/' + id + '/upi', { upiId: upiId }).then(data); },
            groups: function () { return $http.get(API + '/groups').then(data); },
            group: function (id) { return $http.get(API + '/groups/' + id).then(data); },
            createGroup: function (g) { return $http.post(API + '/groups', g).then(data); },
            addMember: function (id, userId) { return $http.post(API + '/groups/' + id + '/members', { userId: userId }).then(data); },
            expenses: function (id) { return $http.get(API + '/groups/' + id + '/expenses').then(data); },
            addExpense: function (id, e) { return $http.post(API + '/groups/' + id + '/expenses', e).then(data); },
            updateExpense: function (eid, e) { return $http.put(API + '/expenses/' + eid, e).then(data); },
            deleteExpense: function (eid) { return $http['delete'](API + '/expenses/' + eid); },
            plan: function (id) { return $http.get(API + '/groups/' + id + '/balances').then(data); },
            trace: function (id) { return $http.get(API + '/groups/' + id + '/settle-trace').then(data); },
            statement: function (id, userId) { return $http.get(API + '/groups/' + id + '/members/' + userId + '/statement').then(data); },
            settlements: function (id) { return $http.get(API + '/groups/' + id + '/settlements').then(data); },
            settle: function (id, s) { return $http.post(API + '/groups/' + id + '/settlements', s).then(data); },
            exportCsv: function (id) { return $http.get(API + '/groups/' + id + '/export', { responseType: 'text' }).then(data); }
        };
    }]);

    function errText(r) {
        return (r && r.data && r.data.error) ? r.data.error : 'Something went wrong. Is the server running?';
    }

    /* The "UPI ID" dialog (views/upi-edit.html) on the group and people pages */
    app.factory('UpiEditor', ['Api', 'UI', function (Api, UI) {
        return function (scope, reload) {
            var upi = scope.upi = { user: null, value: '' };
            upi.open = function (user) { upi.value = user.upiId || ''; upi.user = user; };
            upi.save = function () {
                Api.setUpi(upi.user.id, upi.value).then(function (u) {
                    UI.toast(u.upiId ? 'UPI ID saved' : 'UPI ID removed');
                    upi.user = null;
                    return reload();
                }, function (r) { UI.toast(errText(r), 'err'); });
            };
        };
    }]);

    /* ---------------- navigation ---------------- */
    app.controller('NavCtrl', ['$scope', '$location', function ($scope, $location) {
        $scope.isActive = function (p) {
            var cur = $location.path();
            return p === '/' ? (cur === '/' || cur.indexOf('/groups') === 0) : cur.indexOf(p) === 0;
        };
    }]);

    /* ---------------- dashboard ---------------- */
    app.controller('DashboardCtrl', ['$scope', 'Api', 'UI', '$location', function ($scope, Api, UI, $location) {
        $scope.groups = [];
        $scope.users = [];
        $scope.ui = { showNew: false };

        $scope.load = function () {
            $scope.state = 'loading';
            Api.groups().then(function (g) { $scope.groups = g; $scope.state = 'ready'; },
                              function (r) { $scope.error = errText(r); $scope.state = 'error'; });
            // jQuery AJAX + jQuery.animate() counters for the totals
            $.getJSON(API + '/stats').done(function (s) {
                animateCount('#statSpent', s.totalSpent);
                animateCount('#statGroups', s.groups);
                animateCount('#statExpenses', s.expenses);
                animateCount('#statSettled', s.totalSettled);
            });
        };
        $scope.load();

        $scope.openNewGroup = function () {
            Api.users().then(function (u) {
                $scope.users = u;
                $scope.newG = { name: '', description: '', pick: {} };
                $scope.ui.showNew = true;
            }, function (r) { UI.toast(errText(r), 'err'); });
        };
        $scope.selectedCount = function () {
            if (!$scope.newG) { return 0; }
            return Object.keys($scope.newG.pick).filter(function (k) { return $scope.newG.pick[k]; }).length;
        };
        $scope.createGroup = function () {
            var ids = Object.keys($scope.newG.pick).filter(function (k) { return $scope.newG.pick[k]; }).map(Number);
            Api.createGroup({ name: $scope.newG.name, description: $scope.newG.description, memberIds: ids })
                .then(function (g) {
                    UI.toast('Group "' + g.name + '" created');
                    $location.path('/groups/' + g.id);
                }, function (r) { UI.toast(errText(r), 'err'); });
        };
    }]);

    function reducedMotion() { return window.matchMedia('(prefers-reduced-motion: reduce)').matches; }

    function animateCount(sel, target) {
        var $el = $(sel);
        $({ n: 0 }).animate({ n: Number(target) || 0 }, {
            duration: reducedMotion() ? 0 : 900,
            easing: 'swing',
            step: function (now) { $el.text(Math.round(now).toLocaleString('en-IN')); },
            complete: function () { $el.text(Math.round(Number(target) || 0).toLocaleString('en-IN')); }
        });
    }

    /* ---------------- group page ---------------- */
    app.controller('GroupCtrl', ['$scope', '$routeParams', 'Api', 'UI', 'UpiEditor', '$q', '$timeout', function ($scope, $routeParams, Api, UI, UpiEditor, $q, $timeout) {
        var id = Number($routeParams.id);
        $scope.categories = ['Food', 'Travel', 'Stay', 'Shopping', 'Entertainment', 'Utilities', 'General'];
        $scope.splitTypes = [
            { key: 'EQUAL', label: 'Equally' },
            { key: 'EXACT', label: 'Exact ₹' },
            { key: 'PERCENT', label: 'By %' }
        ];

        $scope.splitName = function (key) { return { EQUAL: 'Equal', EXACT: 'Exact', PERCENT: 'Percent' }[key]; };

        function today() {
            var d = new Date();
            return new Date(d.getFullYear(), d.getMonth(), d.getDate());
        }

        function resetForm() {
            $scope.ex = {
                description: '', amount: null, splitType: 'EQUAL', category: 'Food', date: today(),
                paidBy: $scope.group.members.length ? $scope.group.members[0].id : null
            };
            $scope.parts = $scope.group.members.map(function (m) {
                return { id: m.id, name: m.name, on: true, value: null, share: 0 };
            });
            if ($scope.forms.ef) { $scope.forms.ef.$setPristine(); $scope.forms.ef.$setUntouched(); }
            $scope.recalc();
        }

        // A member added while the form is half filled joins the list without losing what was typed
        function syncParts() {
            $scope.parts = $scope.group.members.map(function (m) {
                return $scope.parts.filter(function (p) { return p.id === m.id; })[0]
                    || { id: m.id, name: m.name, on: !$scope.ex.id, value: null, share: 0 };
            });
            $scope.recalc();
        }

        function categoryTotals(expenses) {
            var sums = {}, all = 0, x = 0;
            expenses.forEach(function (e) { sums[e.category] = (sums[e.category] || 0) + e.amount; all += e.amount; });
            return Object.keys(sums).sort(function (a, b) { return sums[b] - sums[a]; }).map(function (name) {
                var w = sums[name] / all * 1000, pct = sums[name] / all * 100;
                var c = { name: name, total: sums[name], x: x, w: Math.max(w - 3, 1), percent: pct < 1 ? 'under 1%' : Math.round(pct) + '%' };
                x += w;
                return c;
            });
        }

        $scope.load = function () {
            if (!$scope.group) { $scope.state = 'loading'; }
            return $q.all([Api.group(id), Api.expenses(id), Api.plan(id), Api.settlements(id), Api.users(), Api.trace(id)])
                .then(function (r) {
                    var first = !$scope.group;
                    $scope.group = r[0];
                    $scope.expenses = r[1];
                    $scope.plan = r[2];
                    $scope.settlements = r[3];
                    $scope.trace = r[5];
                    $scope.byCategory = categoryTotals(r[1]);
                    var memberIds = r[0].members.map(function (m) { return m.id; });
                    $scope.nonMembers = r[4].filter(function (u) { return memberIds.indexOf(u.id) < 0; });
                    var maxAbs = 0;
                    $scope.plan.balances.forEach(function (b) { maxAbs = Math.max(maxAbs, Math.abs(b.net)); });
                    $scope.maxAbs = maxAbs;
                    if (first) { resetForm(); } else { syncParts(); }
                    $scope.state = 'ready';
                }, function (r) {
                    if ($scope.group) { UI.toast(errText(r), 'err'); return; }
                    $scope.error = errText(r);
                    $scope.state = 'error';
                });
        };
        var load = $scope.load;

        $scope.barWidth = function (net) {
            if (!$scope.maxAbs) { return '0%'; }
            return (Math.abs(net) / $scope.maxAbs * 50).toFixed(1) + '%';
        };

        $scope.setType = function (t) {
            $scope.ex.splitType = t;
            $scope.parts.forEach(function (p) { p.value = null; });
            $scope.recalc();
        };

        // Live preview of the split. Mirrors the server logic exactly (all in paise).
        $scope.recalc = function () {
            if (!$scope.ex) { return; }
            var total = Math.round((Number($scope.ex.amount) || 0) * 100);
            var on = $scope.parts.filter(function (p) { return p.on; });
            $scope.parts.forEach(function (p) { p.share = 0; });
            var ok = on.length > 0 && total > 0, msg = '', sum = 0;

            if ($scope.ex.splitType === 'EQUAL' && on.length) {
                var base = Math.floor(total / on.length), rem = total - base * on.length;
                on.forEach(function (p, i) { p.share = (base + (i < rem ? 1 : 0)) / 100; });
                msg = 'Split equally between ' + on.length;
            } else if ($scope.ex.splitType === 'EXACT') {
                on.forEach(function (p) { p.share = Number(p.value) || 0; sum += Math.round(p.share * 100); });
                ok = ok && sum === total;
                msg = ok ? 'Amounts match the bill' : inrFormat.format(Math.abs(total - sum) / 100) + (sum > total ? ' too much' : ' left to assign');
            } else if ($scope.ex.splitType === 'PERCENT') {
                var pct = 0, assigned = 0;
                on.forEach(function (p) { pct += Number(p.value) || 0; });
                var shares = on.map(function (p) { var s = Math.floor(total * (Number(p.value) || 0) / 100 + 1e-7); assigned += s; return s; });
                var left = total - assigned;
                // left-over paise go only to people whose percentage is above 0, as on the server
                on.forEach(function (p, i) {
                    var extra = Number(p.value) > 0 && left > 0 ? 1 : 0;
                    left -= extra;
                    p.share = (shares[i] + extra) / 100;
                });
                pct = Math.round(pct * 10000) / 10000;
                ok = ok && pct === 100;
                msg = ok ? 'Percentages total 100%' : 'Percentages total ' + pct + '% (need 100%)';
            }
            if (!on.length) { msg = 'Select at least one person'; }
            if (total <= 0) { msg = 'Enter the bill amount'; }
            $scope.split = { ok: ok, msg: msg, total: on.reduce(function (a, p) { return a + p.share; }, 0) };
        };

        $scope.saveExpense = function () {
            var d = $scope.ex.date, iso = d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2);
            var body = {
                description: $scope.ex.description,
                amount: Number($scope.ex.amount),
                paidBy: $scope.ex.paidBy,
                splitType: $scope.ex.splitType,
                category: $scope.ex.category,
                expenseDate: iso,
                participants: $scope.parts.filter(function (p) { return p.on; }).map(function (p) {
                    return { userId: p.id, value: $scope.ex.splitType === 'EQUAL' ? null : Number(p.value) || 0 };
                })
            };
            $scope.saving = true;
            var editing = $scope.ex.id;
            (editing ? Api.updateExpense(editing, body) : Api.addExpense(id, body)).then(function (e) {
                UI.toast((editing ? 'Saved "' : 'Added "') + e.description + '"');
                resetForm();
                return load();
            }, function (r) { UI.toast(errText(r), 'err'); })['finally'](function () { $scope.saving = false; });
        };

        $scope.editExpense = function (e) {
            var ymd = e.expenseDate.split('-').map(Number), percent = e.splitType === 'PERCENT';
            $scope.ex = {
                id: e.id, description: e.description, amount: e.amount, category: e.category, paidBy: e.paidBy,
                date: new Date(ymd[0], ymd[1] - 1, ymd[2]),
                splitType: percent ? 'EXACT' : e.splitType,      // percentages are not stored, rupee shares are
                wasPercent: percent
            };
            $scope.parts = $scope.group.members.map(function (m) {
                var s = e.shares.filter(function (x) { return x.userId === m.id; })[0];
                return { id: m.id, name: m.name, on: !!s, value: s && $scope.ex.splitType === 'EXACT' ? s.amount : null, share: 0 };
            });
            $scope.recalc();
            $timeout(function () {
                document.getElementById('expenseCard').scrollIntoView({ block: 'start', behavior: reducedMotion() ? 'auto' : 'smooth' });
                document.getElementById('exDesc').focus({ preventScroll: true });
            });
        };
        $scope.cancelEdit = resetForm;

        /* ---- find a bill (in the browser) ---- */
        $scope.clearFind = function () { $scope.find = { text: '', category: null, payer: null }; };
        $scope.clearFind();
        $scope.matches = function (e) {
            var f = $scope.find;
            return (!f.text || e.description.toLowerCase().indexOf(f.text.trim().toLowerCase()) >= 0)
                && (!f.category || e.category === f.category) && (!f.payer || e.paidBy === f.payer);
        };

        /* ---- why this balance? ---- */
        $scope.why = { member: null, lines: null };
        $scope.openStatement = function (b) {
            Api.statement(id, b.userId).then(function (lines) { $scope.why = { member: b, lines: lines }; },
                                             function (r) { UI.toast(errText(r), 'err'); });
        };

        /* ---- UPI hand-off ---- */
        function member(userId) { return $scope.group.members.filter(function (m) { return m.id === userId; })[0]; }
        $scope.pay = { p: null };
        $scope.openPay = function (p) { $scope.pay = { p: p, upiId: member(p.toUser).upiId }; };
        $scope.editUpi = function (userId) { $scope.pay.p = null; $scope.upi.open(member(userId)); };
        UpiEditor($scope, load);

        $scope.removeExpense = function (e) {
            UI.confirm('Delete this expense?', '"' + e.description + '" will be removed and balances recalculated.')
                .then(function () { return Api.deleteExpense(e.id); })
                .then(function () { if ($scope.ex.id === e.id) { resetForm(); } })
                .then(function () { UI.toast('Expense deleted'); return load(); },
                      function (r) { if (r) { UI.toast(errText(r), 'err'); } });
        };

        $scope.settle = function (p) {
            UI.confirm('Record this payment?', p.fromName + ' paid ' + p.toName + ' ' + inrFormat.format(p.amount) + '. Only record it once the money has moved.', 'Mark paid')
                .then(function () {
                    return Api.settle(id, { fromUser: p.fromUser, toUser: p.toUser, amount: p.amount, note: 'Settle-up suggestion' });
                })
                .then(function () { UI.toast('Payment recorded'); return load(); },
                      function (r) { if (r) { UI.toast(errText(r), 'err'); } });
        };

        $scope.addMember = function () {
            Api.addMember(id, $scope.sel.memberId).then(function () {
                UI.toast('Member added');
                $scope.sel.memberId = null;
                return load();
            }, function (r) { UI.toast(errText(r), 'err'); });
        };

        $scope.exportCsv = function () {
            Api.exportCsv(id).then(function (csv) {
                var blob = new Blob([csv], { type: 'text/csv' });
                var a = document.createElement('a');
                a.href = URL.createObjectURL(blob);
                a.download = $scope.group.name.replace(/\W+/g, '_') + '_summary.csv';
                a.click();
                URL.revokeObjectURL(a.href);
                UI.toast('CSV downloaded');
            }, function (r) { UI.toast(errText(r), 'err'); });
        };

        $scope.parts = [];
        $scope.forms = {};
        $scope.sel = { memberId: null };
        load();
    }]);

    /* ---------------- people ---------------- */
    app.controller('PeopleCtrl', ['$scope', 'Api', 'UI', 'UpiEditor', function ($scope, Api, UI, UpiEditor) {
        $scope.nu = {};
        $scope.find = { text: '' };
        $scope.state = 'loading';
        var load = $scope.load = function () {
            return Api.users().then(function (u) { $scope.users = u; $scope.state = 'ready'; },
                                    function (r) { $scope.error = errText(r); $scope.state = 'error'; });
        };
        $scope.matches = function (u) {
            return (u.name + ' ' + u.email).toLowerCase().indexOf(($scope.find.text || '').trim().toLowerCase()) >= 0;
        };
        UpiEditor($scope, load);
        $scope.editUpi = $scope.upi.open;
        $scope.addUser = function () {
            Api.addUser($scope.nu).then(function (u) {
                UI.toast(u.name + ' added');
                $scope.nu = {};
                $scope.uf.$setPristine();
                $scope.uf.$setUntouched();
                load();
            }, function (r) { UI.toast(errText(r), 'err'); });
        };
        load();
    }]);
})();
