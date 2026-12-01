// Gold boss: exact re-implementation of the engine + trajectory search.
#pragma GCC optimize("O3,unroll-loops")
#include <bits/stdc++.h>
using namespace std;

// ------------------------------------------------------------------ constants
const int W = 1600, H = 900, R = 30;
const int MAX_SPEED = 20, MAX_REV = 12, BODY_TURN = 10, TURRET_TURN = 15;
#ifndef BSPEED
#define BSPEED 100
#endif
#ifndef FCD
#define FCD 3
#endif
const int BULLET_SPEED = BSPEED, MUZZLE = 40, FIRE_COOLDOWN = FCD;
const int KIT_R = 20, KIT_HEAL = 30;
const int ZONE_START = 120, ZONE_END = 180, ZONE_R0 = 920, ZONE_R1 = 120, ZONE_DMG = 3;
const int RADAR_HALF = 30, RADAR_CLOSE = 300;
const double D2R = 0.017453292519943295, R2D = 57.29577951308232;

// ------------------------------------------------------------- engine helpers
static inline long jround(double x) { return (long)floor(x + 0.5); }  // Java Math.round
static inline long jrint(double x) { return (long)nearbyint(x); }    // Java Math.rint (half to even)
static inline double norm180(double a) {
    double r = fmod(a, 360.0);
    if (r <= -180) r += 360;
    if (r > 180) r -= 360;
    return r;
}
static inline int norm360(int a) { int r = a % 360; return r < 0 ? r + 360 : r; }
static inline double cosd(double a) { return cos(a * D2R); }
static inline double sind(double a) { return sin(a * D2R); }
static inline double angleTo(double x1, double y1, double x2, double y2) { return atan2(y2 - y1, x2 - x1) * R2D; }
static inline int clampi(int v, int lo, int hi) { return max(lo, min(hi, v)); }
static inline int rotateTowards(int cur, double target, int maxT) {
    int diff = (int)jround(norm180(target - cur));
    diff = clampi(diff, -maxT, maxT);
    return norm360(cur + diff);
}

struct Rect { int x, y, w, h; };
vector<Rect> OBS;

static inline double distRect(double px, double py, const Rect& r) {
    double dx = max(max(r.x - px, 0.0), px - (r.x + r.w));
    double dy = max(max(r.y - py, 0.0), py - (r.y + r.h));
    return hypot(dx, dy);
}
static double segRect(double ax, double ay, double bx, double by, const Rect& r) {
    double dx = bx - ax, dy = by - ay, t0 = 0, t1 = 1;
    double p[4] = {-dx, dx, -dy, dy};
    double q[4] = {ax - r.x, r.x + r.w - ax, ay - r.y, r.y + r.h - ay};
    for (int i = 0; i < 4; i++) {
        if (p[i] == 0) { if (q[i] < 0) return -1; }
        else {
            double v = q[i] / p[i];
            if (p[i] < 0) { if (v > t1) return -1; if (v > t0) t0 = v; }
            else { if (v < t0) return -1; if (v < t1) t1 = v; }
        }
    }
    return t0;
}
static double segCircle(double ax, double ay, double bx, double by, double cx, double cy, double rad) {
    double dx = bx - ax, dy = by - ay, fx = ax - cx, fy = ay - cy;
    double a = dx * dx + dy * dy, c = fx * fx + fy * fy - rad * rad;
    if (c <= 0) return 0;
    if (a == 0) return -1;
    double b = 2 * (fx * dx + fy * dy), disc = b * b - 4 * a * c;
    if (disc < 0) return -1;
    double t = (-b - sqrt(disc)) / (2 * a);
    if (t < 0 || t > 1) return -1;
    return t;
}
static inline bool losClear(double ax, double ay, double bx, double by) {
    for (auto& r : OBS) if (segRect(ax, ay, bx, by, r) >= 0) return false;
    return true;
}
static inline bool isFree(int x, int y) {
    if (x < R || y < R || x > W - R || y > H - R) return false;
    for (auto& r : OBS) if (distRect(x, y, r) < R) return false;
    return true;
}
static double advance(int& x, int& y, double ux, double uy, double dist) {
    int sx = x, sy = y;
    double done = 0;
    int steps = (int)floor(dist);
    for (int k = 1; k <= steps + 1; k++) {
        double s = min((double)k, dist);
        if (s <= done) break;
        int nx = (int)jrint(sx + ux * s), ny = (int)jrint(sy + uy * s);
        if (!isFree(nx, ny)) break;
        x = nx; y = ny; done = s;
    }
    return done;
}
static inline double sgn(double v) { return v > 0 ? 1 : (v < 0 ? -1 : 0); }
static void moveTank(int& x, int& y, double ux, double uy, double speed) {
    double done = advance(x, y, ux, uy, speed);
    double rest = speed - done;
    if (rest >= 1) {
        double hx = ux * rest, vy = uy * rest;
        if (advance(x, y, sgn(hx), 0, fabs(hx)) < 1) advance(x, y, 0, sgn(vy), fabs(vy));
    }
}
// DRIVE turn speed
static void drive(int& x, int& y, int& body, int turn, int speed) {
    body = norm360(body + clampi(turn, -BODY_TURN, BODY_TURN));
    speed = clampi(speed, -MAX_REV, MAX_SPEED);
    double heading = body + (speed < 0 ? 180 : 0);
    moveTank(x, y, cosd(heading), sind(heading), abs(speed));
}
static inline int zoneRadius(int turn) {
    if (turn <= ZONE_START) return ZONE_R0;
    if (turn >= ZONE_END) return ZONE_R1;
    return (int)jround(ZONE_R0 - (ZONE_R0 - ZONE_R1) * (double)(turn - ZONE_START) / (ZONE_END - ZONE_START));
}

struct Bullet { int id, owner, x, y, ang; bool alive = true; };

/** Moves a bullet one turn. Returns t of the hit on the circle (cx,cy) or -1; sets alive=false when it stops. */
static double stepBullet(Bullet& b, double cx, double cy, bool checkTank) {
    double ex = b.x + BULLET_SPEED * cosd(b.ang), ey = b.y + BULLET_SPEED * sind(b.ang);
    double tankT = checkTank ? segCircle(b.x, b.y, ex, ey, cx, cy, R) : -1;
    double obsT = 2;
    for (auto& r : OBS) { double t = segRect(b.x, b.y, ex, ey, r); if (t >= 0 && t < obsT) obsT = t; }
    double wt = -1;
    auto mp = [&](double v) { v = max(0.0, min(1.0, v)); wt = wt < 0 ? v : min(wt, v); };
    if (ex < 0) mp(b.x / (b.x - ex));
    if (ex > W) mp((W - b.x) / (ex - b.x));
    if (ey < 0) mp(b.y / (b.y - ey));
    if (ey > H) mp((H - b.y) / (ey - b.y));
    if (wt >= 0 && wt < obsT) obsT = wt;
    if (tankT >= 0 && tankT <= obsT) { b.alive = false; return tankT; }
    if (obsT <= 1) { b.alive = false; return -1; }
    b.x = (int)jrint(ex); b.y = (int)jrint(ey);
    return -1;
}

#ifdef SIMTEST
// ------------------------------------------------- check against the Java engine dump
int main(int argc, char** argv) {
    ifstream in(argv[1]);
    int games; in >> games;
    long tankChecks = 0, tankBad = 0, bulletChecks = 0, bulletBad = 0, skipped = 0;
    for (int gi = 0; gi < games; gi++) {
        int n; in >> n; OBS.assign(n, Rect());
        for (auto& r : OBS) in >> r.x >> r.y >> r.w >> r.h;
        int turns; in >> turns;
        for (int t = 0; t < turns; t++) {
            int turn; in >> turn;
            int nt; in >> nt;
            vector<array<int, 8>> tk(nt);
            for (auto& a : tk) for (int& v : a) in >> v;
            int nb; in >> nb;
            vector<Bullet> bs(nb);
            for (auto& b : bs) in >> b.id >> b.owner >> b.x >> b.y >> b.ang;
            vector<array<int, 4>> cmd(nt);
            for (auto& c : cmd) for (int& v : c) in >> v;
            vector<array<int, 7>> after(nt);
            for (auto& a : after) for (int& v : a) in >> v;
            int na; in >> na;
            map<int, array<int, 4>> bafter;
            for (int i = 0; i < na; i++) { array<int, 4> a; for (int& v : a) in >> v; bafter[a[0]] = a; }
            // tanks
            vector<int> px(nt), py(nt);
            for (int i = 0; i < nt; i++) {
                int x = tk[i][2], y = tk[i][3], body = tk[i][4];
                if (tk[i][6] > 0) drive(x, y, body, cmd[i][0], cmd[i][1]);
                px[i] = x; py[i] = y;
                bool near = false;
                for (int j = 0; j < nt; j++) if (j != i && tk[j][6] > 0 && hypot(tk[i][2] - tk[j][2], tk[i][3] - tk[j][3]) < 110) near = true;
                if (near || tk[i][6] == 0) { skipped++; continue; }
                tankChecks++;
                if (x != after[i][1] || y != after[i][2] || body != after[i][3]) tankBad++;
            }
            // existing bullets vs the real new tank positions
            for (auto& b : bs) {
                double ex = b.x + BULLET_SPEED * cosd(b.ang), ey = b.y + BULLET_SPEED * sind(b.ang);
                double bestT = 2;
                for (int i = 0; i < nt; i++) {
                    if (tk[i][0] == b.owner || tk[i][6] == 0) continue;  // owner holds the shooter id in the dump
                    double tt = segCircle(b.x, b.y, ex, ey, after[i][1], after[i][2], R);
                    if (tt >= 0 && tt < bestT) bestT = tt;
                }
                Bullet d = b;
                stepBullet(d, 0, 0, false);  // obstacles + walls only
                double obsT = 2;
                for (auto& r : OBS) { double tt = segRect(b.x, b.y, ex, ey, r); if (tt >= 0 && tt < obsT) obsT = tt; }
                bool wallStop = !d.alive;
                bool expectAlive = !(bestT <= 1 && (bestT <= obsT || true)) && !wallStop;
                if (bestT <= 1) {
                    // a tank is hit unless an obstacle/wall comes first
                    expectAlive = false;
                }
                bulletChecks++;
                bool realAlive = bafter.count(b.id);
                if (realAlive != expectAlive) bulletBad++;
                else if (realAlive && (bafter[b.id][1] != d.x || bafter[b.id][2] != d.y)) bulletBad++;
            }
            // new bullets
            for (int i = 0; i < nt; i++) {
                if (tk[i][6] == 0 || !cmd[i][3] || tk[i][7] != 0) continue;
                int tur = norm360(tk[i][5] + clampi(cmd[i][2], -TURRET_TURN, TURRET_TURN));
                if (tur != after[i][4]) { bulletBad++; continue; }
                int bx = (int)jrint(after[i][1] + MUZZLE * cosd(tur)), by = (int)jrint(after[i][2] + MUZZLE * sind(tur));
                bool blocked = false;
                for (auto& r : OBS) if (segRect(after[i][1], after[i][2], bx, by, r) >= 0) blocked = true;
                if (bx < 0 || bx > W || by < 0 || by > H) blocked = true;  // muzzle outside the arena
                bool found = false;
                for (auto& [id, a] : bafter) if (a[1] == bx && a[2] == by && a[3] == tur) found = true;
                bool inEnemy = false;
                for (int j = 0; j < nt; j++) if (j != i && tk[j][6] > 0 && hypot(bx - after[j][1], by - after[j][2]) <= R) inEnemy = true;
                bulletChecks++;
                if (found != (!blocked && !inEnemy)) bulletBad++;
            }
        }
    }
    printf("tanks checked %ld, mismatches %ld (skipped near other tanks %ld)\nbullets checked %ld, mismatches %ld\n",
           tankChecks, tankBad, skipped, bulletChecks, bulletBad);
}
#else
// ---------------------------------------------------------------------- bot
struct Tank { int id, owner, x, y, body, turret, hp, cd; };
struct Kit { int x, y, cd; };
struct Memory { double x, y, vx, vy; int seen, hp, cd; };

chrono::steady_clock::time_point turnStart;
static inline double elapsedMs() {
    return chrono::duration<double, milli>(chrono::steady_clock::now() - turnStart).count();
}
mt19937 rng(12345);

const int HORIZON = 10;
struct Plan { int turn[HORIZON], speed[HORIZON]; double score; };

int TPP;
map<int, Memory> memory;
set<int> deadEnemies;  // destroyed enemy tanks (always listed with health 0)
map<int, Plan> lastPlan;
map<int, pair<int, int>> waypoint;
map<int, deque<pair<int, int>>> history;
struct ShellMem { Bullet b; int seen; };
map<int, ShellMem> enemyShells;  // enemy shells seen before: they keep flying straight when they leave the radar
map<int, int> shooterOf;  // own shell id -> id of the tank that fired it (given in the health field)
int turnNo = 0;

struct Context {
    vector<Bullet> enemyBullets;  // every shell that can hit this tank (enemy shells + teammate shells)
    vector<Kit> kits;
    vector<Tank> mine;
    // predicted enemy positions (target), per future step
    bool hasTarget = false;
    double tx, ty, tvx, tvy;
    int targetCd = 0;
    vector<pair<double, double>> mateTraj;  // teammate predicted trajectory
    double goalX, goalY;
    bool explore = false;
};

/** Score of a plan for one tank, simulating the engine exactly for this tank and the visible enemy shells. */
double evaluate(const Tank& me, const Plan& p, const Context& ctx, vector<pair<double, double>>* traj) {
    int x = me.x, y = me.y, body = me.body, hp = me.hp, cd = me.cd;
    vector<Bullet> bs = ctx.enemyBullets;
    double score = 0, decay = 1.0;
    if (traj) traj->clear();
    for (int k = 0; k < HORIZON; k++) {
        int turn = turnNo + k;
        drive(x, y, body, p.turn[k], p.speed[k]);
        if (traj) traj->push_back({(double)x, (double)y});
        // shells
#ifndef DODGE_STEPS
#define DODGE_STEPS HORIZON
#endif
        for (auto& b : bs) {
            if (!b.alive || k >= DODGE_STEPS) continue;
            double t = stepBullet(b, x, y, true);
            if (t >= 0) { score -= 120 * decay; hp -= 10; }
        }
        // zone
        double dz = hypot(x - W / 2.0, y - H / 2.0);
        if (dz > zoneRadius(turn)) { score -= 25 * decay; hp -= ZONE_DMG; }
        else if (dz > zoneRadius(turn + 6) - 20) score -= 4 * decay;
        // kits
        for (auto& kt : ctx.kits) {
            if (kt.cd <= k && hypot(x - kt.x, y - kt.y) <= R + KIT_R && me.hp < 100) {
                score += min(KIT_HEAL, 100 - me.hp) * 2.5 * decay;
            }
        }
        // teammate spacing
        if (k < (int)ctx.mateTraj.size()) {
            double dm = hypot(x - ctx.mateTraj[k].first, y - ctx.mateTraj[k].second);
            if (dm < 150) score -= (150 - dm) * 0.3 * decay;
        }
        // enemy: distance and exposure
        if (ctx.hasTarget) {
            double ex = ctx.tx + ctx.tvx * (k + 1), ey = ctx.ty + ctx.tvy * (k + 1);
            ex = min(max(ex, 30.0), W - 30.0); ey = min(max(ey, 30.0), H - 30.0);
            double d = hypot(x - ex, y - ey);
            if (d < 75) score -= 40 * decay;
            bool los = losClear(x, y, ex, ey);
            int myCd = max(0, cd - k - 1);
            int enCd = max(0, ctx.targetCd - k - 1);
            if (los) {
                // be visible when we can shoot and they cannot, hide otherwise
                if (enCd <= 1) score -= (d < 350 ? 10 : 5) * decay;
                if (myCd <= 1) score += 6 * decay;
            } else if (myCd > 2) score += 3 * decay;
            score -= fabs(d - 380) * 0.012 * decay;
        }
        decay *= 0.88;
    }
    if (ctx.explore) score -= hypot(x - ctx.goalX, y - ctx.goalY) * 0.05;
    if (!ctx.hasTarget && !ctx.explore) score -= hypot(x - W / 2.0, y - H / 2.0) * 0.01;
    // avoid getting stuck in corners
    if (x < 70 || x > W - 70 || y < 70 || y > H - 70) score -= 5;
    return score;
}

Plan randomPlan() {
    Plan p;
    int t = (int)(rng() % 21) - 10, s = (int)(rng() % 33) - 12;
    if (rng() % 3 == 0) s = 20;
    for (int k = 0; k < HORIZON; k++) {
        if (rng() % 4 == 0) t = (int)(rng() % 21) - 10;
        if (rng() % 6 == 0) s = (int)(rng() % 33) - 12;
        p.turn[k] = t; p.speed[k] = s;
    }
    return p;
}
Plan mutate(const Plan& src) {
    Plan p = src;
    int k = rng() % HORIZON;
    int kind = rng() % 3;
    if (kind == 0) { int t = (int)(rng() % 21) - 10; for (int i = k; i < HORIZON; i++) p.turn[i] = t; }
    else if (kind == 1) { int s = (int)(rng() % 33) - 12; for (int i = k; i < HORIZON; i++) p.speed[i] = s; }
    else { p.turn[k] = clampi(p.turn[k] + (int)(rng() % 9) - 4, -10, 10); p.speed[k] = clampi(p.speed[k] + (int)(rng() % 13) - 6, -12, 20); }
    return p;
}

Plan search(const Tank& me, const Context& ctx, double budgetMs) {
    double start = elapsedMs();
    vector<Plan> pool;
    // warm start: last plan shifted by one turn
    if (lastPlan.count(me.id)) {
        Plan p = lastPlan[me.id];
        for (int k = 0; k + 1 < HORIZON; k++) { p.turn[k] = p.turn[k + 1]; p.speed[k] = p.speed[k + 1]; }
        pool.push_back(p);
    }
    // a few simple plans
    int simple[][2] = {{0, 20}, {10, 20}, {-10, 20}, {0, -12}, {10, -12}, {-10, -12}, {0, 0}, {10, 10}, {-10, 10}};
    for (auto& sp : simple) { Plan p; for (int k = 0; k < HORIZON; k++) { p.turn[k] = sp[0]; p.speed[k] = sp[1]; } pool.push_back(p); }
    for (auto& p : pool) p.score = evaluate(me, p, ctx, nullptr);
    Plan best = *max_element(pool.begin(), pool.end(), [](const Plan& a, const Plan& b) { return a.score < b.score; });
    int iter = 0;
    while (true) {
        if ((iter & 15) == 0 && elapsedMs() - start > budgetMs) break;
        iter++;
        Plan c = (rng() % 4 == 0) ? randomPlan() : mutate(best);
        c.score = evaluate(me, c, ctx, nullptr);
        if (c.score > best.score) best = c;
    }
    lastPlan[me.id] = best;
    return best;
}

/** Predicted positions of a teammate: mates[m][k] = position after k+1 turns (k=0 is the end of this turn). */
typedef vector<vector<pair<double, double>>> MateTrajs;
static pair<double, double> matePos(const vector<pair<double, double>>& tr, int k) {
    return tr[min(k, (int)tr.size() - 1)];
}
/** Does a shell fired now with turret angle 'ang' hit the predicted target before any teammate?
 *  Returns hit turn or -1 (friendly fire: a teammate in the way makes the shot unsafe). */
int shotHits(const Tank& me, int ang, double ex, double ey, double vx, double vy, const MateTrajs& mates) {
    int bx = (int)jrint(me.x + MUZZLE * cosd(ang)), by = (int)jrint(me.y + MUZZLE * sind(ang));
    for (auto& r : OBS) if (segRect(me.x, me.y, bx, by, r) >= 0) return -1;
    for (auto& tr : mates) { auto mp = matePos(tr, 0); if (hypot(bx - mp.first, by - mp.second) <= R + 6) return -1; }
    if (hypot(bx - (ex + vx), by - (ey + vy)) <= R) return 0;
    Bullet b{0, 1, bx, by, ang};
    for (int j = 1; j <= 25; j++) {
        double ex2 = b.x + BULLET_SPEED * cosd(b.ang), ey2 = b.y + BULLET_SPEED * sind(b.ang);
        for (auto& tr : mates) {
            // a little margin: the teammate may not follow its predicted path exactly
            auto mp = matePos(tr, j);
            double tm = segCircle(b.x, b.y, ex2, ey2, mp.first, mp.second, R + 12);
            if (tm < 0) continue;
            double tt = segCircle(b.x, b.y, ex2, ey2, ex + vx * (j + 1), ey + vy * (j + 1), R);
            if (tt < 0 || tm <= tt) return -1;
        }
        double cx = ex + vx * (j + 1), cy = ey + vy * (j + 1);
        double t = stepBullet(b, cx, cy, true);
        if (t >= 0) return j;
        if (!b.alive) return -1;
    }
    return -1;
}


#ifdef CROSSFIRE
// ---------------------------------------------------------------- coverage shooting (experiment)
// Shoots where the enemy cannot escape: a shell is scored by how many of the enemy's possible moves it hits,
// and the shells already in flight (including the teammate's shell of this turn) are taken into account.
const int EH = 20;
typedef vector<array<pair<int, int>, EH>> ETrajs;
static ETrajs enemyTrajs(const Tank& e) {
    ETrajs res;
    for (int t : {-10, 0, 10}) for (int sp : {-12, -6, 0, 10, 20}) {
        array<pair<int, int>, EH> tr;
        int x = e.x, y = e.y, b = e.body;
        for (int k = 0; k < EH; k++) { drive(x, y, b, t, sp); tr[k] = {x, y}; }
        res.push_back(tr);
    }
    return res;
}
static unsigned shellMask(Bullet b, bool spawnNow, const ETrajs& trajs) {
    unsigned m = 0;
    for (size_t i = 0; i < trajs.size(); i++) {
        Bullet q = b;
        int k0 = 0;
        if (spawnNow) {
            if (hypot(q.x - trajs[i][0].first, q.y - trajs[i][0].second) <= R) { m |= 1u << i; continue; }
            k0 = 1;
        }
        for (int k = k0; k < EH && q.alive; k++) {
            if (stepBullet(q, trajs[i][k].first, trajs[i][k].second, true) >= 0) { m |= 1u << i; break; }
        }
    }
    return m;
}
#endif

int main() {
    int w, h; cin >> w >> h >> TPP;
    int n; cin >> n; OBS.assign(n, Rect());
    for (auto& r : OBS) cin >> r.x >> r.y >> r.w >> r.h;
    vector<int> myIds;
    while (true) {
        int cnt;
        if (!(cin >> cnt)) break;
        turnStart = chrono::steady_clock::now();
        turnNo++;
        vector<Tank> mine;
        map<int, Tank> seen;
        Context ctx;
        vector<Bullet> ownBullets;
        int zoneCd = 999;
        for (int i = 0; i < cnt; i++) {
            int id, owner, x, y, a, ta, hp, cd; string type;
            cin >> id >> type >> owner >> x >> y >> a >> ta >> hp >> cd;
            if (type == "TANK") {
                Tank t{id, owner, x, y, a, ta, hp, cd};
                if (owner == 1) { if (hp > 0) mine.push_back(t); } else if (hp > 0) seen[id] = t; else deadEnemies.insert(id);
            } else if (type == "SHELL") {
                if (owner == 0) ctx.enemyBullets.push_back(Bullet{id, 0, x, y, a});
                else { ownBullets.push_back(Bullet{id, 1, x, y, a}); if (hp >= 0) shooterOf[id] = hp; }  // health = shooter id
            } else if (type == "REPAIR") {
                ctx.kits.push_back(Kit{x, y, cd});
            } else if (type == "ZONE") { zoneCd = cd; }
        }
        (void)zoneCd;
        {
            // remember enemy shells and extrapolate those that left the radar (they fly straight)
            set<int> now;
            for (auto& b : ctx.enemyBullets) { now.insert(b.id); enemyShells[b.id] = ShellMem{b, turnNo}; }
            for (auto it = enemyShells.begin(); it != enemyShells.end();) {
                if (now.count(it->first)) { ++it; continue; }
                Bullet& b = it->second.b;
                stepBullet(b, 0, 0, false);  // one turn of flight (walls and obstacles only)
                bool near = false;
                for (auto& t : mine) if (hypot(b.x - t.x, b.y - t.y) < 300) near = true;  // inside our radar disc: it would be visible, so it is gone
                if (!b.alive || near || turnNo - it->second.seen > 12) { it = enemyShells.erase(it); continue; }
                ctx.enemyBullets.push_back(b);
                ++it;
            }
        }
        if (myIds.empty()) for (auto& t : mine) myIds.push_back(t.id);
        // memory of enemies
        for (auto& [id, e] : seen) {
            Memory m{(double)e.x, (double)e.y, 0, 0, turnNo, e.hp, e.cd};
            if (memory.count(id) && memory[id].seen == turnNo - 1) {
                m.vx = e.x - memory[id].x; m.vy = e.y - memory[id].y;
            }
            memory[id] = m;
        }
        for (int id : deadEnemies) memory.erase(id);
        for (auto it = memory.begin(); it != memory.end();) {
            Memory& m = it->second;
            int age = turnNo - m.seen;
            bool drop = age > 20;
            if (age > 0) {
                double ex = m.x + m.vx * age, ey = m.y + m.vy * age;
                for (auto& t : mine) if (hypot(t.x - ex, t.y - ey) < 250 && losClear(t.x, t.y, ex, ey)) drop = true;
            }
            if (drop) it = memory.erase(it); else ++it;
        }

        map<int, string> orders;
        vector<pair<double, double>> mateTraj;
        vector<Bullet> pendingShells;  // own shells fired this turn by tanks already processed
#ifndef BUDGET_MS
#define BUDGET_MS 30.0
#endif
        double budget = (turnNo == 1 ? 300.0 : BUDGET_MS) / max(1, (int)mine.size());
        for (auto& me : mine) {
            // ---------------- target: focus the weakest reachable enemy
            int tid = -1; double best = 1e18;
            for (auto& [id, m] : memory) {
                int age = turnNo - m.seen;
                double ex = m.x + m.vx * age, ey = m.y + m.vy * age;
                double d = hypot(ex - me.x, ey - me.y);
                double s = d + m.hp * 4 + age * 60 - (age == 0 && losClear(me.x, me.y, ex, ey) ? 300 : 0);
                if (s < best) { best = s; tid = id; }
            }
            Context c = ctx;
            c.mine = mine;
            c.mateTraj = mateTraj;
            for (auto& b : ownBullets) if (shooterOf[b.id] != me.id) c.enemyBullets.push_back(b);
            // teammates' predicted paths for the fire filter: planned path if already searched, else standing still
            MateTrajs mates;
            for (auto& o : mine) {
                if (o.id == me.id) continue;
                if (o.id != mine[0].id || mateTraj.empty()) mates.push_back(vector<pair<double, double>>(1, {(double)o.x, (double)o.y}));
                else mates.push_back(mateTraj);
            }
            string cmdTurret, cmdFire;
            int fireTid = -1;
            if (tid >= 0) {
                Memory& m = memory[tid];
                int age = turnNo - m.seen;
                double vx = age > 3 ? 0 : m.vx, vy = age > 3 ? 0 : m.vy;
                c.hasTarget = true;
                c.tx = m.x + m.vx * age; c.ty = m.y + m.vy * age; c.tvx = vx; c.tvy = vy;
                c.targetCd = max(0, m.cd - age);
                // ------------- aim: intercept point
                double ax = c.tx, ay = c.ty;
                for (int it = 0; it < 6; it++) {
                    double d = max(0.0, hypot(ax - me.x, ay - me.y) - MUZZLE);
                    double k = d / BULLET_SPEED + 1;
                    ax = c.tx + vx * k; ay = c.ty + vy * k;
                }
                double want = angleTo(me.x, me.y, ax, ay);
                int diff = (int)jround(norm180(want - me.turret));
                diff = clampi(diff, -TURRET_TURN, TURRET_TURN);
                int newTurret = norm360(me.turret + diff);
                cmdTurret = "TURN " + to_string(diff);
                if (age == 0) fireTid = tid;
                if (me.cd == 0 && age == 0) {
#ifdef LOOSE_FIRE
                    // medium boss: fires as soon as the turret is roughly aligned, without simulating the shell
                    double d = hypot(ax - me.x, ay - me.y);
                    double tol = max(2.0, atan2(R * 0.8, max(1.0, d)) * R2D);
                    if (fabs(norm180(want - newTurret)) <= tol && losClear(me.x, me.y, ax, ay)) cmdFire = "FIRE";
#else
                    int hitTurn = shotHits(me, newTurret, c.tx, c.ty, vx, vy, mates);
                    if (hitTurn >= 0 && hitTurn <= 20) cmdFire = "FIRE";
#endif
                }
            } else {
                // radar sweep, alternate direction per tank
                cmdTurret = string("TURN ") + ((me.id % 2 == 0) ? "15" : "-15");
                auto& wp = waypoint[me.id];
                auto& hist = history[me.id];
                bool stuck = hist.size() >= 8 && hypot(hist.front().first - me.x, hist.front().second - me.y) < 25;
                int zr = zoneRadius(turnNo + 10) - 60;
                if (wp == pair<int, int>{0, 0}) wp = {W - me.x, H - me.y};
                if (hypot(wp.first - me.x, wp.second - me.y) < 100 || stuck || hypot(wp.first - W / 2.0, wp.second - H / 2.0) > zr) {
                    for (int tries = 0; tries < 100; tries++) {
                        int cx = 100 + rng() % (W - 200), cy = 100 + rng() % (H - 200);
                        if (hypot(cx - W / 2.0, cy - H / 2.0) > max(60.0, zr * 0.8)) continue;
                        if (isFree(cx, cy)) { wp = {cx, cy}; break; }
                    }
                    hist.clear();
                }
                c.explore = true; c.goalX = wp.first; c.goalY = wp.second;
            }
            Plan p = search(me, c, budget);
            vector<pair<double, double>> traj;
            evaluate(me, p, c, &traj);
            mateTraj = traj;
#ifdef CROSSFIRE
            if (fireTid >= 0 && me.cd <= 1) {
                cmdFire.clear();
                const Tank& e = seen[fireTid];
                ETrajs trajs = enemyTrajs(e);
                unsigned m0 = 0;
                for (auto& b : ownBullets) m0 |= shellMask(b, false, trajs);
                for (auto& b : pendingShells) m0 |= shellMask(b, true, trajs);
                int nx = me.x, ny = me.y, nb = me.body;
                drive(nx, ny, nb, p.turn[0], p.speed[0]);
                int bestD = 0, bestScore = -1; unsigned bestM = 0; Bullet bestShell{0, 1, 0, 0, 0};
                for (int d = -TURRET_TURN; d <= TURRET_TURN; d++) {
                    int ang = norm360(me.turret + d);
                    int bx = (int)jrint(nx + MUZZLE * cosd(ang)), by = (int)jrint(ny + MUZZLE * sind(ang));
                    bool bad = false;
                    for (auto& r : OBS) if (segRect(nx, ny, bx, by, r) >= 0) bad = true;
                    if (bad) continue;
                    // friendly fire: never send a shell through a teammate's predicted path
                    for (auto& tr : mates) {
                        Bullet q{0, 1, bx, by, ang};
                        auto mp = matePos(tr, 0);
                        if (hypot(bx - mp.first, by - mp.second) <= R + 12) { bad = true; break; }
                        for (int k = 1; k < EH && q.alive && !bad; k++) {
                            auto mk = matePos(tr, k);
                            double ex2 = q.x + BULLET_SPEED * cosd(q.ang), ey2 = q.y + BULLET_SPEED * sind(q.ang);
                            if (segCircle(q.x, q.y, ex2, ey2, mk.first, mk.second, R + 12) >= 0) bad = true;
                            stepBullet(q, 0, 0, false);
                        }
                    }
                    if (bad) continue;
                    Bullet b{0, 1, bx, by, ang};
                    unsigned m = shellMask(b, true, trajs);
                    int score = __builtin_popcount(m & ~m0) * 3 + __builtin_popcount(m);
                    if (score > bestScore || (score == bestScore && abs(d) < abs(bestD))) { bestScore = score; bestD = d; bestM = m; bestShell = b; }
                }
                if (bestScore > 0) {
                    cmdTurret = "TURN " + to_string(bestD);
                    int gain = __builtin_popcount(bestM & ~m0);
                    if (me.cd == 0 && gain >= max(2, (int)trajs.size() / 4)) { cmdFire = "FIRE"; pendingShells.push_back(bestShell); }
                }
            }
#endif
            string o = "DRIVE " + to_string(p.turn[0]) + " " + to_string(p.speed[0]) + ";" + cmdTurret;
            if (!cmdFire.empty()) o += ";" + cmdFire;
            orders[me.id] = o;
            auto& hist = history[me.id];
            hist.push_back({me.x, me.y});
            if (hist.size() > 8) hist.pop_front();
        }
        for (int id : myIds) cout << (orders.count(id) ? orders[id] : "WAIT") << "\n";
        cout.flush();
    }
}
#endif
