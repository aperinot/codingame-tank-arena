"""Generates config/levelN/statement_{en,fr}.html (and welcome files) from the templates below.

Run from the project root:  python3 tools/gen_statements.py
Blocks: [[L1]]..[[/L1]] league 1 only, [[L2]]..[[/L2]] league 2 only, [[L3]]..[[/L3]] league 3 only,
        [[L2+]], [[L3+]], [[L4+]] that league and above, [[L-2]] league 1 only, [[L-3]] leagues 1 to 2.
(See apply_league for the mapping of these historical tags to the 4 actual leagues.)
"""
import re
import os
import hashlib as _hashlib

LEAGUES = [1, 2, 3, 4]

# CodinGame hosts every viewer asset at this prefix (per game), named by the SHA-256 of the file.
ASSET_CDN = 'https://cdn-games.codingame.com/community/1169499-1795848339122/'
_ASSETS = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/resources/view/assets')


def asset_url(name):
    with open(os.path.join(_ASSETS, name), 'rb') as f:
        return ASSET_CDN + _hashlib.sha256(f.read()).hexdigest() + '.' + name.rsplit('.', 1)[1]


def figure(name, alt):
    return ('<div style="text-align: center; margin: 8px 0 14px 0;"><img src="%s" alt="%s" '
            'style="width: 100%%; max-width: 640px; border-radius: 6px;" /></div>' % (asset_url(name), alt))


def section(cls, icon, title, body):
    return f'''  <div class="statement-section {cls}">
    <h1>
      <span class="icon {icon}">&nbsp;</span>
      <span>{title}</span>
    </h1>
    {body}
  </div>
'''


def blk(title, body):
    return f'''<div class="blk">
      <div class="title">{title}</div>
      <div class="text">{body}</div>
    </div>'''


def conditions(victory_title, victory, defeat_title, defeat):
    return f'''
      <div class="statement-victory-conditions">
        <div class="icon victory"></div>
        <div class="blk">
          <div class="title">{victory_title}</div>
          <div class="text"><ul style="padding-top:0; padding-bottom:0;">{victory}</ul></div>
        </div>
      </div>
      <div class="statement-lose-conditions">
        <div class="icon lose"></div>
        <div class="blk">
          <div class="title">{defeat_title}</div>
          <div class="text"><ul style="padding-top:0; padding-bottom:0;">{defeat}</ul></div>
        </div>
      </div>'''


NEW = '<div style="color: #7cc576; background-color: rgba(124, 197, 118,.1); padding: 2px;"><p style="text-align: center">{}</p></div>'
NL = '[[{t}]]statement-new-league-rule[[/{t}]]'  # class of a block that is new in the league of tag t


def xy(a, b):
    return '(%s, %s)' % (a, b)


V = lambda n: '<var>%s</var>' % n
C = lambda n: '<const>%s</const>' % n
A = lambda n: '<action>%s</action>' % n
SEP = C(';')

T = {
'en': dict(
league_new='[[L2]]' + NEW.format('<b>New in this league: fog of war, obstacles and a safe zone.</b> Enemy tanks and shells are only visible inside your radar, obstacles block tanks, shells and radar, and the zone shrinks at the end of the game. Tip: turn on <b>RADAR</b> in the player settings to see what your tanks see.') + '[[/L2]]'
           '[[L4]]' + NEW.format('<b>New in this league: 2 tanks per player, friendly fire and repair kits.</b>') + '[[/L4]]',
goal_title='The Goal',
goal='<div class="statement-goal-content">Destroy the enemy [[L-3]]tank[[/L-3]][[L4+]]tanks[[/L4+]] before [[L-3]]it destroys yours[[/L-3]][[L4+]]they destroy yours[[/L4+]].</div>',
rules_title='Rules',
rules=f'''<div class="statement-rules-content">
      The game is played by {C(2)} players in a rectangular arena of {C(1600)} × {C(900)} units.
      {xy(C(0), C(0))} is the top-left corner.
      [[L-3]]Each player controls {C(1)} tank.[[/L-3]]
      [[L4+]]<div class="{NL.format(t='L4')}">Each player controls {C(2)} tanks.</div>[[/L4+]]
      <br>

      <strong>Angles</strong> are in degrees: {C(0)} points east (right), {C(90)} points south (down). Positive rotations are clockwise.<br>
      ''' + figure('diagram_angles.png', 'Coordinates and angles') + f'''

      <strong>Tanks</strong>
      <ul>
        <li>A tank is a circle of radius {C(30)} with {C(100)} health points. Health never goes below {C(0)}: a tank is <b>destroyed</b> as soon as its health reaches {C(0)}. Its wreck stays on the map but no longer blocks anything.</li>
        <li>Its <b>body</b> and its <b>turret</b> rotate independently.</li>
        <li>{A('MOVE')} {V('x')} {V('y')}: the body turns towards {xy(V('x'), V('y'))} by at most {C(10)}° per turn, then the tank drives forward at up to {C(20)} units per turn, never past the target. The more the body is misaligned with the target, the slower it goes (speed is multiplied by the cosine of the remaining angle, and is {C(0)} beyond 90°).</li>
        <li>{A('BACK')} {V('x')} {V('y')}: reverse gear. The <b>rear</b> of the tank turns towards {xy(V('x'), V('y'))} by at most {C(10)}° per turn, then the tank drives backwards at up to {C(12)} units per turn, never past the target (same cosine rule).</li>
        <li>{A('AIM')} {V('x')} {V('y')}: the turret turns towards {xy(V('x'), V('y'))} by at most {C(15)}° per turn.</li>
        <li>Tanks cannot leave the arena[[L3+]] nor enter obstacles[[/L3+]]: a tank drives until it touches what blocks it, then slides along it. Two tanks that would overlap stop when they touch (see Expert Rules).</li>
      </ul>

      <strong>Shooting</strong>
      <ul>
        <li>{A('FIRE')} shoots a shell in the direction of the turret (after its rotation this turn), from the end of the barrel ({C(40)} units from the center of the tank).</li>
        <li>A tank can only fire when its {V('cooldown')} is {C(0)}. Firing sets it to {C(3)}. It then decreases by {C(1)} at the end of each following turn, so a tank fires at most once every {C(4)} turns.</li>
        <li>Shells travel in a straight line at {C(100)} units per turn. A shell that touches [[L-3]]the enemy tank[[/L-3]][[L4+]]a tank[[/L4+]] deals {C(10)} damage and disappears. Shells that leave the arena disappear.</li>
      </ul>
      [[L4+]]
      <div class="{NL.format(t='L4')}">
      <ul>
        <li><b>Friendly fire:</b> shells also hit your own tanks. Only the tank that fired a shell can never be hit by it.</li>
      </ul>
      </div>
      [[/L4+]]
      [[L2+]]
      <div class="{NL.format(t='L2')}">
      <strong>Radar</strong>
      <ul>
        <li>Your radar is attached to your turret. It covers a cone of {C(60)}° in total ({C(30)}° on each side of the direction of the turret) and, around the tank, a disc of radius {C(300)}.</li>
        <li>You only see an alive enemy tank if its center is inside the radar of one of your tanks[[L3+]], and only if the segment between the centers of the two tanks does not cross an obstacle[[/L3+]].</li>
        <li>Enemy shells follow the same rule: you only see them inside your radar. Your own shells[[L4+]], the repair kits[[/L4+]] and destroyed tanks are always visible.</li>
      </ul>
      ''' + figure('diagram_radar.png', 'Radar: 60 degree cone on the turret and 300 unit disc, blocked by obstacles') + f'''
      </div>
      [[/L2+]]
      [[L3+]]
      <div class="{NL.format(t='L3')}">
      <strong>Obstacles</strong>
      <ul>
        <li>The arena contains rectangular obstacles, given at the start of the game. The layout is random but symmetric: it is the same for both players, rotated by 180° around the center of the arena.</li>
        <li>Shells explode against obstacles. Obstacles also block the radar's line of sight.</li>
        <li>Obstacles are crates, straight walls and L-shaped walls (an L is given as {C(2)} rectangles that touch). There is always a free space of at least {C(80)} units between two different pieces, and between an obstacle and the edge of the arena.</li>
        <li>No obstacle is ever closer than {C(160)} units to the center of the arena: the final safe zone is always free.</li>
      </ul>
      </div>
      <div class="{NL.format(t='L3')}">
      <strong>Safe zone</strong>
      <ul>
        <li>The safe zone is a circle centered on {xy(C(800), C(450))}. Its radius is {C(920)} (the whole arena) until turn {C(120)}, then shrinks linearly to {C(120)} at turn {C(180)}, and stays at {C(120)} until the end: radius = round({C(920)} − {C(800)} × (turn − {C(120)}) / {C(60)}).</li>
        <li>At the end of each turn, every tank whose center is farther than the radius from the center of the arena loses {C(3)} health points.</li>
      </ul>
      </div>
      [[/L3+]]
      [[L4+]]
      <div class="{NL.format(t='L4')}">
      <strong>Repair kits</strong>
      <ul>
        <li>Pairs of repair kits (symmetric positions) appear on turns {C(30)}, {C(70)} and {C(110)}. Each kit is announced {C(5)} turns before it can be collected.</li>
        <li>A tank whose center comes within {C(50)} units of a collectable kit repairs {C(30)} health points (up to {C(100)}) and the kit disappears. If several tanks reach the same kit on the same turn, they are all repaired.</li>
      </ul>
      </div>
      [[/L4+]]

      <strong>Actions</strong><br>
      Each turn, output <b>one line per tank you started with</b>, in increasing {V('entityId')} order[[L4+]] (lines for destroyed tanks must still be printed: they are ignored)[[/L4+]].
      Each line contains one or several commands separated by {SEP}, for example {A('MOVE 800 450;AIM 1200 300;FIRE')}. Numbers may be given with decimals: they are rounded to the nearest integer.
      <ul>
        <li>{A('MOVE')} {V('x')} {V('y')}, {A('BACK')} {V('x')} {V('y')}, {A('AIM')} {V('x')} {V('y')} and {A('FIRE')}: as described above.</li>
        <li>Expert commands, for exact control:
          <ul>
            <li>{A('DRIVE')} {V('angle')} {V('speed')}: turns the body by {V('angle')} degrees (clamped to [{C(-10)}, {C(10)}]), then drives at {V('speed')} (clamped to [{C(-12)}, {C(20)}], negative = backwards). There is no cosine rule: {A('MOVE')} and {A('BACK')} slow down while turning so as not to drive away from their target, whereas {A('DRIVE')} always drives at the requested speed.</li>
            <li>{A('TURN')} {V('angle')}: turns the turret by {V('angle')} degrees (clamped to [{C(-15)}, {C(15)}]).</li>
            <li>Positive angles turn clockwise.</li>
          </ul>
        </li>
        <li>{A('MSG')} {V('text')}: displays a short message above your tank (at most {C(24)} characters, without {C(';')}).</li>
        <li>{A('WAIT')}: does nothing.</li>
      </ul>
      Within one line:
      <ul>
        <li>if there are several movement orders ({A('MOVE')}, {A('BACK')}, {A('DRIVE')}), several turret orders ({A('AIM')}, {A('TURN')}) or several {A('MSG')}, the last one is used;</li>
        <li>extra {A('FIRE')} commands are ignored: a tank fires at most one shell per turn;</li>
        <li>{A('WAIT')} is ignored when the line contains other commands.</li>
      </ul>

      <strong>End of the game</strong>
      <ul>
        <li>The game ends when a player has no tank left, or after {C(200)} turns.</li>
      </ul>
    </div>''' + conditions(
        'Victory Conditions',
        f'<li>At the end of the game, you have more health points than your opponent, adding up all your tanks. The number of surviving tanks does not matter.</li>',
        'Defeat Conditions',
        f'<li>At the end of the game, you have fewer health points than your opponent.</li>'
        f'<li>Your program does not provide a valid output in time for one of your tanks, or outputs an invalid command.</li>')
    + '<br>Equal health at the end of the game is a draw.',
expert_title='Expert Rules',
expert=f'''<div class="statement-expert-rules-content">
      Each turn is resolved in this order:
      <ol>
        <li>Turrets rotate.</li>
        <li>Bodies rotate, then tanks move (backwards for {A('BACK')} and negative {A('DRIVE')} speeds), one unit at a time along their direction (positions rounded to the nearest integer). A tank stops at its last position that is inside [{C(30)}, {C(1570)}] × [{C(30)}, {C(870)}][[L3+]] and at least {C(30)} units away from every obstacle[[/L3+]]. The rest of its movement is then used to slide: first its horizontal part, or if that does not move the tank at all, its vertical part (with the same unit-by-unit rule).</li>
        <li>Two tanks closer than {C(60)} are both moved back along their movement of this turn, by steps of 5%, until they no longer overlap. Only the movement of this turn is undone: a tank that did not move (for example with {A('WAIT')}) stays where it is.[[L4+]] When a tank overlaps several tanks, all pairs are resolved at the same time and the tank takes the largest pull-back; this is repeated until no tanks overlap.[[/L4+]]</li>
        [[L4+]]<li>Tanks collect repair kits.</li>[[/L4+]]
        <li>Existing shells move. A shell stops at the first thing its path crosses: [[L-3]]the enemy tank's circle[[/L-3]][[L4+]]the circle of an alive tank other than its shooter[[/L4+]] (hit)[[L3+]], an obstacle[[/L3+]] or the edge of the arena. Shell positions are rounded.</li>
        <li>New shells are created at the end of the barrel (rounded).[[L3+]] If the barrel crosses an obstacle, the shell explodes against it.[[/L3+]] If the end of the barrel is outside the arena, the shell explodes against the edge. A new shell that spawns inside [[L-3]]the enemy tank[[/L-3]][[L4+]]another alive tank[[/L4+]] hits it immediately.</li>
        <li>Shell damage is applied[[L3+]], then tanks outside the safe zone lose {C(3)} health[[/L3+]]. Health is clamped to {C(0)}. Cooldowns decrease.</li>
      </ol>
      Positions are rounded to the nearest integer, and exact halves to the nearest even integer (Java <code>Math.rint</code>), so that both sides of the arena are treated the same. Rotation steps are rounded to the nearest integer number of degrees.<br><br>
      The source code of the referee is available on <a href="https://github.com/aperinot/codingame-tank-arena" target="_blank" rel="noopener">GitHub</a> (the rules are in <code>Game.java</code>).
    </div>''',
proto_title='Game Protocol',
init_title='Initialization Input',
init=f'''<span class="statement-lineno">Line 1:</span> 2 space-separated integers {V('arenaWidth')} and {V('arenaHeight')}: the size of the arena.<br>
      <span class="statement-lineno">Line 2:</span> an integer {V('tanksPerPlayer')}: the number of tanks each player starts with.<br>
      <span class="statement-lineno">Line 3:</span> an integer {V('obstacleCount')}: the number of obstacles[[L-2]] (always {C(0)} in this league)[[/L-2]].<br>
      <span class="statement-lineno">Next {V('obstacleCount')} lines:</span> 4 space-separated integers {V('obstacleX')} {V('obstacleY')} {V('obstacleWidth')} {V('obstacleHeight')}: an obstacle whose top-left corner is {xy(V('obstacleX'), V('obstacleY'))}.''',
turn_title='Input for One Game Turn',
turn=f'''<span class="statement-lineno">First line:</span> an integer {V('entityCount')}: the number of entities you can see.<br>
      <span class="statement-lineno">Next {V('entityCount')} lines:</span> an integer {V('entityId')}, a string {V('entityType')}, then 7 space-separated integers {V('owner')} {V('x')} {V('y')} {V('angle')} {V('turretAngle')} {V('health')} {V('cooldown')}.
      <ul>
        <li>{V('entityId')}: unique id of the entity. A tank keeps the same id for the whole game.[[L3+]] The safe zone has id {C(-1)}.[[/L3+]]</li>
        <li>{V('entityType')}: {C('TANK')}, {C('SHELL')}[[L4+]], {C('REPAIR')}[[/L4+]][[L3+]] or {C('ZONE')}[[/L3+]].</li>
        <li>{V('owner')}: {C(1)} if it is yours, {C(0)} if it is the enemy's[[L3+]], {C(-1)} for [[L4+]]repair kits and [[/L4+]]the safe zone[[/L3+]].</li>
        <li>{V('x')}, {V('y')}: position of the center of the entity.</li>
        <li>{V('angle')}: direction of the tank's body, or of the shell. {C(-1)} otherwise.</li>
        <li>{V('turretAngle')}: direction of the tank's turret. {C(-1)} otherwise.</li>
        <li>{V('health')}:
          <ul>
            <li>tank: remaining health ({C(0)} if destroyed);</li>
            <li>shell: {V('entityId')} of the tank that fired it if it is yours, {C(-1)} for enemy shells;</li>
            [[L4+]]<li>repair kit: amount repaired;</li>[[/L4+]]
            [[L3+]]<li>safe zone: current radius.</li>[[/L3+]]
          </ul>
        </li>
        <li>{V('cooldown')}:
          <ul>
            <li>tank: number of turns before it can {A('FIRE')} again ({C(0)} = now);</li>
            <li>shell: {C(-1)};</li>
            [[L4+]]<li>repair kit: number of turns before it can be collected ({C(0)} = now);</li>[[/L4+]]
            [[L3+]]<li>safe zone: number of turns before it starts shrinking ({C(0)} once it has started).</li>[[/L3+]]
          </ul>
        </li>
      </ul>
      Your tanks always come first, in increasing {V('entityId')} order, destroyed ones included.[[L2+]] Alive enemy tanks are only listed when they are inside your radar. Destroyed enemy tanks are always listed, with {V('health')} = {C(0)}.[[/L2+]]''',
out_title='Output',
out=f'''{V('tanksPerPlayer')} lines, one per tank you started with[[L4+]] (destroyed ones included)[[/L4+]], in increasing {V('entityId')} order.
      Each line contains one or several commands separated by {SEP}: {A('MOVE')} {V('x')} {V('y')}, {A('BACK')} {V('x')} {V('y')}, {A('AIM')} {V('x')} {V('y')}, {A('DRIVE')} {V('angle')} {V('speed')}, {A('TURN')} {V('angle')}, {A('FIRE')}, {A('MSG')} {V('text')} or {A('WAIT')}.''',
cons_title='Constraints',
cons=f'''[[L-3]]{V('tanksPerPlayer')} = {C(1)}[[/L-3]][[L4+]]{V('tanksPerPlayer')} = {C(2)}[[/L4+]]<br>
      [[L-2]]{V('obstacleCount')} = {C(0)}[[/L-2]][[L3+]]{C(4)} ≤ {V('obstacleCount')} ≤ {C(20)}<br>
      {C(40)} ≤ {V('obstacleWidth')}, {V('obstacleHeight')} ≤ {C(340)}[[/L3+]]<br>
      Response time per turn ≤ {C(50)} ms<br>
      Response time for the first turn ≤ {C(1000)} ms''',
tips_title='Where to start?',
tips='''<div class="statement-story-background">
      [[L1]]Standing still is the surest way to lose: keep moving! Then remember that shells take time to travel: aim where the enemy <i>will be</i>, not where it is.[[/L1]]
      [[L2]]Sweep your turret to find the enemy, remember where you last saw it, and do not forget that aiming far ahead of a moving target can make it leave your radar.[[/L2]]
      [[L3]]Obstacles are cover: reload behind them, peek out to shoot, and never waste a shell on a wall. And do not get caught outside the zone at the end![[/L3]]
      [[L4+]]Two tanks see more than one: share what they see, focus your fire on the same target, and go for repair kits when you are hurt.[[/L4+]]
    </div>''',
credits_title='Credits',
credits='''<div class="statement-story-background">
      This game is inspired by <a href="http://fightcodegame.com/" target="_blank" rel="noopener">FightCode</a>, a browser game created in 2012 in which players programmed tanks in JavaScript and watched them fight in an arena. Thanks to its creators for the original idea.
    </div>''',
),
'fr': dict(
league_new='[[L2]]' + NEW.format('<b>Nouveau dans cette ligue : brouillard de guerre, obstacles et zone sûre.</b> Les tanks et les obus ennemis ne sont visibles que dans votre radar, les obstacles bloquent les tanks, les obus et le radar, et la zone rétrécit en fin de partie. Astuce : activez <b>RADAR</b> dans les réglages du lecteur pour voir ce que voient vos tanks.') + '[[/L2]]'
           '[[L4]]' + NEW.format('<b>Nouveau dans cette ligue : 2 tanks par joueur, tir ami et kits de réparation.</b>') + '[[/L4]]',
goal_title='Objectif',
goal="<div class=\"statement-goal-content\">Détruisez [[L-3]]le tank ennemi avant qu'il ne détruise le vôtre[[/L-3]][[L4+]]les tanks ennemis avant qu'ils ne détruisent les vôtres[[/L4+]].</div>",
rules_title='Règles',
rules=f'''<div class="statement-rules-content">
      La partie oppose {C(2)} joueurs dans une arène rectangulaire de {C(1600)} × {C(900)} unités.
      {xy(C(0), C(0))} est le coin en haut à gauche.
      [[L-3]]Chaque joueur contrôle {C(1)} tank.[[/L-3]]
      [[L4+]]<div class="{NL.format(t='L4')}">Chaque joueur contrôle {C(2)} tanks.</div>[[/L4+]]
      <br>

      Les <strong>angles</strong> sont en degrés : {C(0)} pointe vers l'est (droite), {C(90)} vers le sud (bas). Les rotations positives vont dans le sens horaire.<br>
      ''' + figure('diagram_angles.png', 'Coordonnées et angles') + f'''

      <strong>Tanks</strong>
      <ul>
        <li>Un tank est un cercle de rayon {C(30)} avec {C(100)} points de vie. Les points de vie ne descendent jamais sous {C(0)} : un tank est <b>détruit</b> dès qu'ils atteignent {C(0)}. Son épave reste sur la carte mais ne bloque plus rien.</li>
        <li>Son <b>châssis</b> et sa <b>tourelle</b> tournent indépendamment.</li>
        <li>{A('MOVE')} {V('x')} {V('y')} : le châssis tourne vers {xy(V('x'), V('y'))} d'au plus {C(10)}° par tour, puis le tank avance jusqu'à {C(20)} unités par tour, sans jamais dépasser la cible. Plus le châssis est mal orienté par rapport à la cible, plus il va lentement (la vitesse est multipliée par le cosinus de l'angle restant, et vaut {C(0)} au-delà de 90°).</li>
        <li>{A('BACK')} {V('x')} {V('y')} : marche arrière. L'<b>arrière</b> du tank tourne vers {xy(V('x'), V('y'))} d'au plus {C(10)}° par tour, puis le tank recule jusqu'à {C(12)} unités par tour, sans jamais dépasser la cible (même règle du cosinus).</li>
        <li>{A('AIM')} {V('x')} {V('y')} : la tourelle tourne vers {xy(V('x'), V('y'))} d'au plus {C(15)}° par tour.</li>
        <li>Les tanks ne peuvent pas sortir de l'arène[[L3+]] ni entrer dans un obstacle[[/L3+]] : un tank avance jusqu'au contact, puis glisse le long de ce qui le bloque. Deux tanks qui se percuteraient s'arrêtent au contact (voir Règles avancées).</li>
      </ul>

      <strong>Tir</strong>
      <ul>
        <li>{A('FIRE')} tire un obus dans la direction de la tourelle (après sa rotation de ce tour), depuis le bout du canon (à {C(40)} unités du centre du tank).</li>
        <li>Un tank ne peut tirer que si son {V('cooldown')} vaut {C(0)}. Tirer le fixe à {C(3)}. Il diminue ensuite de {C(1)} à la fin de chaque tour suivant : un tank tire donc au plus une fois tous les {C(4)} tours.</li>
        <li>Les obus vont en ligne droite à {C(100)} unités par tour. Un obus qui touche [[L-3]]le tank ennemi[[/L-3]][[L4+]]un tank[[/L4+]] inflige {C(10)} dégâts et disparaît. Les obus qui sortent de l'arène disparaissent.</li>
      </ul>
      [[L4+]]
      <div class="{NL.format(t='L4')}">
      <ul>
        <li><b>Tir ami :</b> les obus touchent aussi vos propres tanks. Seul le tank qui a tiré un obus ne peut jamais être touché par celui-ci.</li>
      </ul>
      </div>
      [[/L4+]]
      [[L2+]]
      <div class="{NL.format(t='L2')}">
      <strong>Radar</strong>
      <ul>
        <li>Votre radar est fixé sur votre tourelle. Il couvre un cône de {C(60)}° au total ({C(30)}° de chaque côté de la direction de la tourelle) et, autour du tank, un disque de rayon {C(300)}.</li>
        <li>Vous ne voyez un tank ennemi en vie que si son centre est dans le radar d'un de vos tanks[[L3+]], et seulement si le segment entre les centres des deux tanks ne traverse aucun obstacle[[/L3+]].</li>
        <li>Les obus ennemis suivent la même règle : vous ne les voyez que dans votre radar. Vos propres obus[[L4+]], les kits de réparation[[/L4+]] et les tanks détruits sont toujours visibles.</li>
      </ul>
      ''' + figure('diagram_radar.png', 'Radar : cône de 60 degrés sur la tourelle et disque de 300 unités, bloqués par les obstacles') + f'''
      </div>
      [[/L2+]]
      [[L3+]]
      <div class="{NL.format(t='L3')}">
      <strong>Obstacles</strong>
      <ul>
        <li>L'arène contient des obstacles rectangulaires, donnés en début de partie. Leur disposition est aléatoire mais symétrique : identique pour les deux joueurs, tournée de 180° autour du centre de l'arène.</li>
        <li>Les obus explosent contre les obstacles. Les obstacles bloquent aussi la vue du radar.</li>
        <li>Les obstacles sont des caisses, des murs droits et des murs en L (un L est donné sous forme de {C(2)} rectangles qui se touchent). Il y a toujours un espace libre d'au moins {C(80)} unités entre deux pièces différentes, et entre un obstacle et le bord de l'arène.</li>
        <li>Aucun obstacle n'est jamais à moins de {C(160)} unités du centre de l'arène : la zone sûre finale est toujours dégagée.</li>
      </ul>
      </div>
      <div class="{NL.format(t='L3')}">
      <strong>Zone sûre</strong>
      <ul>
        <li>La zone sûre est un cercle centré en {xy(C(800), C(450))}. Son rayon vaut {C(920)} (toute l'arène) jusqu'au tour {C(120)}, puis rétrécit linéairement jusqu'à {C(120)} au tour {C(180)}, et reste à {C(120)} jusqu'à la fin : rayon = arrondi({C(920)} − {C(800)} × (tour − {C(120)}) / {C(60)}).</li>
        <li>À la fin de chaque tour, chaque tank dont le centre est à plus du rayon du centre de l'arène perd {C(3)} points de vie.</li>
      </ul>
      </div>
      [[/L3+]]
      [[L4+]]
      <div class="{NL.format(t='L4')}">
      <strong>Kits de réparation</strong>
      <ul>
        <li>Des paires de kits (positions symétriques) apparaissent aux tours {C(30)}, {C(70)} et {C(110)}. Chaque kit est annoncé {C(5)} tours avant de pouvoir être ramassé.</li>
        <li>Un tank dont le centre arrive à moins de {C(50)} unités d'un kit ramassable récupère {C(30)} points de vie (jusqu'à {C(100)}) et le kit disparaît. Si plusieurs tanks atteignent le même kit au même tour, ils sont tous réparés.</li>
      </ul>
      </div>
      [[/L4+]]

      <strong>Actions</strong><br>
      À chaque tour, affichez <b>une ligne par tank de départ</b>, dans l'ordre croissant des {V('entityId')}[[L4+]] (les lignes des tanks détruits doivent quand même être affichées : elles sont ignorées)[[/L4+]].
      Chaque ligne contient une ou plusieurs commandes séparées par {SEP}, par exemple {A('MOVE 800 450;AIM 1200 300;FIRE')}. Les nombres peuvent avoir des décimales : ils sont arrondis à l'entier le plus proche.
      <ul>
        <li>{A('MOVE')} {V('x')} {V('y')}, {A('BACK')} {V('x')} {V('y')}, {A('AIM')} {V('x')} {V('y')} et {A('FIRE')} : comme décrit ci-dessus.</li>
        <li>Commandes expertes, pour un contrôle exact :
          <ul>
            <li>{A('DRIVE')} {V('angle')} {V('vitesse')} : tourne le châssis de {V('angle')} degrés (borné à [{C(-10)}, {C(10)}]), puis avance à {V('vitesse')} (bornée à [{C(-12)}, {C(20)}], négatif = marche arrière). Sans règle du cosinus : {A('MOVE')} et {A('BACK')} ralentissent pendant qu'ils tournent pour ne pas vous éloigner de la cible, alors que {A('DRIVE')} roule toujours à la vitesse demandée.</li>
            <li>{A('TURN')} {V('angle')} : tourne la tourelle de {V('angle')} degrés (borné à [{C(-15)}, {C(15)}]).</li>
            <li>Un angle positif tourne dans le sens horaire.</li>
          </ul>
        </li>
        <li>{A('MSG')} {V('texte')} : affiche un court message au-dessus de votre tank ({C(24)} caractères au plus, sans {C(';')}).</li>
        <li>{A('WAIT')} : ne fait rien.</li>
      </ul>
      Dans une même ligne :
      <ul>
        <li>s'il y a plusieurs ordres de déplacement ({A('MOVE')}, {A('BACK')}, {A('DRIVE')}), plusieurs ordres de tourelle ({A('AIM')}, {A('TURN')}) ou plusieurs {A('MSG')}, c'est le dernier qui compte ;</li>
        <li>les {A('FIRE')} en trop sont ignorés : un tank tire au plus un obus par tour ;</li>
        <li>{A('WAIT')} est ignoré si la ligne contient d'autres commandes.</li>
      </ul>

      <strong>Fin de partie</strong>
      <ul>
        <li>La partie s'arrête quand un joueur n'a plus de tank, ou après {C(200)} tours.</li>
      </ul>
    </div>''' + conditions(
        'Conditions de victoire',
        "<li>À la fin de la partie, vous avez plus de points de vie que votre adversaire, en additionnant tous vos tanks. Le nombre de tanks survivants ne compte pas.</li>",
        'Conditions de défaite',
        "<li>À la fin de la partie, vous avez moins de points de vie que votre adversaire.</li>"
        "<li>Votre programme ne fournit pas à temps une sortie valide pour l'un de vos tanks, ou envoie une commande invalide.</li>")
    + '<br>À égalité de points de vie en fin de partie, le match est nul.',
expert_title='Règles avancées',
expert=f'''<div class="statement-expert-rules-content">
      Chaque tour est résolu dans cet ordre :
      <ol>
        <li>Les tourelles tournent.</li>
        <li>Les châssis tournent, puis les tanks avancent (ou reculent pour {A('BACK')} et une vitesse {A('DRIVE')} négative), unité par unité dans leur direction (positions arrondies à l'entier le plus proche). Un tank s'arrête à sa dernière position située dans [{C(30)}, {C(1570)}] × [{C(30)}, {C(870)}][[L3+]] et à au moins {C(30)} unités de tout obstacle[[/L3+]]. Le reste de son déplacement sert à glisser : d'abord sa partie horizontale, ou si elle ne fait pas bouger le tank, sa partie verticale (même règle unité par unité).</li>
        <li>Deux tanks à moins de {C(60)} l'un de l'autre reculent tous les deux le long de leur déplacement du tour, par pas de 5 %, jusqu'à ne plus se chevaucher. Seul le déplacement de ce tour est annulé : un tank qui n'a pas bougé (par exemple avec {A('WAIT')}) reste où il est.[[L4+]] Si un tank en chevauche plusieurs, toutes les paires sont traitées en même temps et le tank prend le plus grand recul ; on recommence tant que des tanks se chevauchent.[[/L4+]]</li>
        [[L4+]]<li>Les tanks ramassent les kits de réparation.</li>[[/L4+]]
        <li>Les obus existants avancent. Un obus s'arrête sur le premier élément que sa trajectoire traverse : [[L-3]]le cercle du tank ennemi[[/L-3]][[L4+]]le cercle d'un tank en vie autre que son tireur[[/L4+]] (touché)[[L3+]], un obstacle[[/L3+]] ou le bord de l'arène. Les positions des obus sont arrondies.</li>
        <li>Les nouveaux obus apparaissent au bout du canon (arrondi).[[L3+]] Si le canon traverse un obstacle, l'obus explose contre celui-ci.[[/L3+]] Si le bout du canon est hors de l'arène, l'obus explose contre le bord. Un obus qui apparaît dans [[L-3]]le tank ennemi[[/L-3]][[L4+]]un autre tank en vie[[/L4+]] le touche immédiatement.</li>
        <li>Les dégâts des obus sont appliqués[[L3+]], puis les tanks hors de la zone sûre perdent {C(3)} points de vie[[/L3+]]. Les points de vie ne descendent pas sous {C(0)}. Les cooldowns diminuent.</li>
      </ol>
      Les positions sont arrondies à l'entier le plus proche, et les demis exacts à l'entier pair le plus proche (<code>Math.rint</code> en Java), pour que les deux côtés de l'arène soient traités à l'identique. Les pas de rotation sont arrondis au degré entier le plus proche.<br><br>
      Le code source du referee est disponible sur <a href="https://github.com/aperinot/codingame-tank-arena" target="_blank" rel="noopener">GitHub</a> (les règles sont dans <code>Game.java</code>).
    </div>''',
proto_title='Protocole de jeu',
init_title="Entrées d'initialisation",
init=f'''<span class="statement-lineno">Ligne 1 :</span> 2 entiers séparés par un espace {V('arenaWidth')} et {V('arenaHeight')} : la taille de l'arène.<br>
      <span class="statement-lineno">Ligne 2 :</span> un entier {V('tanksPerPlayer')} : le nombre de tanks de chaque joueur au départ.<br>
      <span class="statement-lineno">Ligne 3 :</span> un entier {V('obstacleCount')} : le nombre d'obstacles[[L-2]] (toujours {C(0)} dans cette ligue)[[/L-2]].<br>
      <span class="statement-lineno">Les {V('obstacleCount')} lignes suivantes :</span> 4 entiers séparés par des espaces {V('obstacleX')} {V('obstacleY')} {V('obstacleWidth')} {V('obstacleHeight')} : un obstacle dont le coin en haut à gauche est {xy(V('obstacleX'), V('obstacleY'))}.''',
turn_title='Entrées pour un tour de jeu',
turn=f'''<span class="statement-lineno">Première ligne :</span> un entier {V('entityCount')} : le nombre d'entités visibles.<br>
      <span class="statement-lineno">Les {V('entityCount')} lignes suivantes :</span> un entier {V('entityId')}, une chaîne {V('entityType')}, puis 7 entiers séparés par des espaces {V('owner')} {V('x')} {V('y')} {V('angle')} {V('turretAngle')} {V('health')} {V('cooldown')}.
      <ul>
        <li>{V('entityId')} : identifiant unique de l'entité. Un tank garde le même identifiant toute la partie.[[L3+]] La zone sûre a l'identifiant {C(-1)}.[[/L3+]]</li>
        <li>{V('entityType')} : {C('TANK')}, {C('SHELL')}[[L4+]], {C('REPAIR')}[[/L4+]][[L3+]] ou {C('ZONE')}[[/L3+]].</li>
        <li>{V('owner')} : {C(1)} si l'entité vous appartient, {C(0)} si elle appartient à l'ennemi[[L3+]], {C(-1)} pour [[L4+]]les kits de réparation et [[/L4+]]la zone sûre[[/L3+]].</li>
        <li>{V('x')}, {V('y')} : position du centre de l'entité.</li>
        <li>{V('angle')} : direction du châssis du tank, ou de l'obus. {C(-1)} sinon.</li>
        <li>{V('turretAngle')} : direction de la tourelle du tank. {C(-1)} sinon.</li>
        <li>{V('health')} :
          <ul>
            <li>tank : points de vie restants ({C(0)} s'il est détruit) ;</li>
            <li>obus : {V('entityId')} du tank qui l'a tiré si c'est le vôtre, {C(-1)} pour un obus ennemi ;</li>
            [[L4+]]<li>kit de réparation : quantité réparée ;</li>[[/L4+]]
            [[L3+]]<li>zone sûre : rayon actuel.</li>[[/L3+]]
          </ul>
        </li>
        <li>{V('cooldown')} :
          <ul>
            <li>tank : nombre de tours avant de pouvoir tirer ({A('FIRE')}) à nouveau ({C(0)} = maintenant) ;</li>
            <li>obus : {C(-1)} ;</li>
            [[L4+]]<li>kit de réparation : nombre de tours avant de pouvoir le ramasser ({C(0)} = maintenant) ;</li>[[/L4+]]
            [[L3+]]<li>zone sûre : nombre de tours avant qu'elle commence à rétrécir ({C(0)} une fois commencé).</li>[[/L3+]]
          </ul>
        </li>
      </ul>
      Vos tanks sont toujours donnés en premier, par {V('entityId')} croissant, y compris les tanks détruits.[[L2+]] Les tanks ennemis en vie ne sont donnés que s'ils sont dans votre radar. Les tanks ennemis détruits sont toujours donnés, avec {V('health')} = {C(0)}.[[/L2+]]''',
out_title='Sortie',
out=f'''{V('tanksPerPlayer')} lignes, une par tank de départ[[L4+]] (tanks détruits compris)[[/L4+]], par {V('entityId')} croissant.
      Chaque ligne contient une ou plusieurs commandes séparées par {SEP} : {A('MOVE')} {V('x')} {V('y')}, {A('BACK')} {V('x')} {V('y')}, {A('AIM')} {V('x')} {V('y')}, {A('DRIVE')} {V('angle')} {V('vitesse')}, {A('TURN')} {V('angle')}, {A('FIRE')}, {A('MSG')} {V('texte')} ou {A('WAIT')}.''',
cons_title='Contraintes',
cons=f'''[[L-3]]{V('tanksPerPlayer')} = {C(1)}[[/L-3]][[L4+]]{V('tanksPerPlayer')} = {C(2)}[[/L4+]]<br>
      [[L-2]]{V('obstacleCount')} = {C(0)}[[/L-2]][[L3+]]{C(4)} ≤ {V('obstacleCount')} ≤ {C(20)}<br>
      {C(40)} ≤ {V('obstacleWidth')}, {V('obstacleHeight')} ≤ {C(340)}[[/L3+]]<br>
      Temps de réponse par tour ≤ {C(50)} ms<br>
      Temps de réponse au premier tour ≤ {C(1000)} ms''',
tips_title='Par où commencer ?',
tips='''<div class="statement-story-background">
      [[L1]]Rester immobile est le meilleur moyen de perdre : bougez ! Ensuite, souvenez-vous que les obus mettent du temps à arriver : visez là où l'ennemi <i>sera</i>, pas là où il est.[[/L1]]
      [[L2]]Balayez avec votre tourelle pour trouver l'ennemi, retenez où vous l'avez vu en dernier, et n'oubliez pas que viser très en avance une cible mobile peut la faire sortir de votre radar.[[/L2]]
      [[L3]]Les obstacles sont des abris : rechargez derrière, sortez pour tirer, et ne gâchez jamais un obus contre un mur. Et ne vous laissez pas surprendre hors de la zone en fin de partie ![[/L3]]
      [[L4+]]Deux tanks voient plus qu'un : partagez ce qu'ils voient, concentrez vos tirs sur la même cible, et filez vers les kits quand vous êtes touché.[[/L4+]]
    </div>''',
credits_title='Crédits',
credits='''<div class="statement-story-background">
      Ce jeu est inspiré de <a href="http://fightcodegame.com/" target="_blank" rel="noopener">FightCode</a>, un jeu de navigateur créé en 2012 dans lequel les joueurs programmaient des tanks en JavaScript et les regardaient s'affronter dans une arène. Merci à ses créateurs pour l'idée originale.
    </div>''',
),
}

WELCOME = {
2: {'en': '''<p>Welcome to the next league!</p><p>Three new rules: the <b>fog of war</b> (you only see enemy tanks and shells inside your radar, a 60° cone attached to your turret, or within 300 units), <b>obstacles</b> (given in the initialization input, they block tanks, shells and radar) and a <b>safe zone</b> that shrinks towards the center from turn 120 (tanks outside it lose 3 health per turn).</p>''',
    'fr': '''<p>Bienvenue dans la ligue suivante !</p><p>Trois nouvelles règles : le <b>brouillard de guerre</b> (vous ne voyez les tanks et les obus ennemis que dans votre radar, un cône de 60° fixé sur votre tourelle, ou à moins de 300 unités), les <b>obstacles</b> (donnés dans les entrées d'initialisation, ils bloquent les tanks, les obus et le radar) et une <b>zone sûre</b> qui rétrécit vers le centre à partir du tour 120 (les tanks en dehors perdent 3 points de vie par tour).</p>'''},
3: {'en': '''<p>Welcome to the final rules!</p><p>You now command <b>2 tanks</b>: print one line per tank, in increasing id order. Watch out for <b>friendly fire</b>: your shells also hit your other tank. <b>Repair kits</b> appear on the map and restore 30 health. The boss of this league simulates the game exactly and searches for its best moves: beat it to reach the top league.</p>''',
    'fr': '''<p>Bienvenue dans les règles finales !</p><p>Vous commandez maintenant <b>2 tanks</b> : affichez une ligne par tank, par id croissant. Attention au <b>tir ami</b> : vos obus touchent aussi votre autre tank. Des <b>kits de réparation</b> apparaissent sur la carte et rendent 30 points de vie. Le boss de cette ligue simule le jeu à l'identique et cherche ses meilleurs coups : battez-le pour atteindre la ligue du sommet.</p>'''},
4: {'en': '''<p>Congratulations, you reached the top league! The rules do not change any more: may the best tank win.</p>''',
    'fr': '''<p>Bravo, vous avez atteint la ligue du sommet ! Les règles ne changent plus : que le meilleur tank gagne.</p>'''},
}


def apply_league(text, league):
    # Tags name the feature that was introduced in the original 5-step design:
    # L2 = fog, L3 = obstacles + zone, L4 = 2 tanks + kits. Mapping to the 4 actual leagues:
    # league 1: basics, league 2: fog + obstacles + zone, league 3: + 2 tanks + kits, league 4: same rules (top).
    rules = {
        'L1': league == 1, 'L2': league == 2, 'L3': league == 2, 'L4': league == 3,
        'L2\\+': league >= 2, 'L3\\+': league >= 2, 'L4\\+': league >= 3,
        'L-2': league <= 1, 'L-3': league <= 2,
    }
    for tag, cond in rules.items():
        plain = tag.replace('\\', '')
        text = re.sub(r'\[\[' + tag + r'\]\](.*?)\[\[/' + tag + r'\]\]',
                      lambda m: m.group(1) if cond else '', text, flags=re.S)
        assert '[[' + plain + ']]' not in text, plain
    assert '[[' not in text, text[text.index('[['):text.index('[[') + 40]
    return text


def build(lang, league):
    t = T[lang]
    proto = f'''<div class="statement-section statement-protocol">
    <h1>
      <span class="icon icon-protocol">&nbsp;</span>
      <span>{t['proto_title']}</span>
    </h1>
    {blk(t['init_title'], t['init'])}
    {blk(t['turn_title'], t['turn'])}
    {blk(t['out_title'], t['out'])}
    {blk(t['cons_title'], t['cons'])}
  </div>
'''
    html = '<div id="statement_back" class="statement_back" style="display:none"></div>\n<div class="statement-body">\n'
    html += '  ' + t['league_new'] + '\n'
    html += section('statement-goal', 'icon-goal', t['goal_title'], t['goal'])
    html += section('statement-rules', 'icon-rules', t['rules_title'], t['rules'])
    html += section('statement-expertrules', 'icon-expertrules', t['expert_title'], t['expert'])
    html += '  ' + proto
    html += section('statement-story', 'icon-story', t['tips_title'], t['tips'])
    html += section('statement-story', 'icon-story', t['credits_title'], t['credits'])
    html += '</div>\n'
    html = apply_league(html, league)
    return html.replace(' class=""', '')


if __name__ == '__main__':
    for league in LEAGUES:
        d = os.path.join('config', 'level%d' % league)
        os.makedirs(d, exist_ok=True)
        for lang in ('en', 'fr'):
            with open(os.path.join(d, 'statement_%s.html' % lang), 'w') as f:
                f.write(build(lang, league))
            if league in WELCOME:
                with open(os.path.join(d, 'welcome_%s.html' % lang), 'w') as f:
                    f.write('<div class="statement-body">' + WELCOME[league][lang] + '</div>')
    print('ok')
