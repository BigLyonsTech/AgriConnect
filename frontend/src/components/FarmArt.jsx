/**
 * AgriConnect's own drawings: animals, crops and the farm scene. All inline SVG,
 * so nothing is fetched and the scene follows light and dark mode (styles/farm.css).
 * Animals share a 160x120 box and stand on y=112; crops share a 64x64 box.
 */

const Leg = ({ x, y = 76, w = 8, fill, hoof = '#3d3029' }) => (
  <><rect x={x} y={y} width={w} height={112 - y} rx="3" fill={fill} /><rect x={x} y="106" width={w} height="6" rx="2" fill={hoof} /></>
);

const Cattle = () => (
  <>
    <path d="M36 50Q22 62 27 86" fill="none" stroke="#d9cfbf" strokeWidth="4" strokeLinecap="round" />
    <ellipse cx="27" cy="90" rx="4" ry="8" fill="#3d3029" />
    <Leg x={56} fill="#c9bda9" /><Leg x={102} fill="#c9bda9" />
    <path d="M34 54Q34 41 48 41L84 41Q91 24 103 27Q111 30 113 41Q125 46 125 62Q125 82 108 84L50 84Q34 82 34 64Z" fill="#fbf7ee" />
    <path d="M34 64Q74 80 125 62Q125 82 108 84L50 84Q34 82 34 64Z" fill="#dfd5c4" />
    <path d="M48 41Q46 58 60 60Q74 58 72 41Z M86 62Q98 56 104 66Q100 76 90 73Z" fill="#4b3d35" />
    <Leg x={42} fill="#f3ecdf" w={9} /><Leg x={112} fill="#f3ecdf" w={9} />
    <path d="M132 36Q121 20 132 5M139 36Q152 21 145 5" fill="none" stroke="#6d5a48" strokeWidth="4.5" strokeLinecap="round" />
    <path d="M110 44L131 34Q141 33 145 43L152 56Q153 65 144 64L132 60L116 68Z" fill="#fbf7ee" />
    <ellipse cx="121" cy="42" rx="9" ry="4" transform="rotate(20 121 42)" fill="#4b3d35" />
    <ellipse cx="147" cy="59" rx="6" ry="5.5" fill="#4b3d35" /><circle cx="137" cy="45" r="2.3" fill="#241b16" />
  </>
);

const Goat = () => (
  <>
    <path d="M47 54L35 39L53 48Z" fill="#7a3f1d" />
    <Leg x={62} fill="#6f3819" w={7} /><Leg x={92} fill="#6f3819" w={7} />
    <path d="M44 60Q44 48 58 48L92 48L108 26L124 38L113 66Q112 84 98 84L58 84Q44 84 44 68Z" fill="#a5582a" />
    <path d="M44 68Q78 80 113 64Q112 84 98 84L58 84Q44 84 44 68Z" fill="#85431e" />
    <path d="M58 48Q70 58 90 48Z" fill="#3d2415" />
    <Leg x={50} fill="#a5582a" w={8} /><Leg x={101} fill="#a5582a" w={8} />
    <path d="M118 22Q114 7 101 8" fill="none" stroke="#e5d3b3" strokeWidth="5" strokeLinecap="round" />
    <path d="M131 42L128 57L121 42Z" fill="#3d2415" />
    <path d="M107 30Q111 19 122 21L140 33Q144 41 136 43L120 44Q107 42 107 30Z" fill="#a5582a" />
    <ellipse cx="108" cy="31" rx="10" ry="4" transform="rotate(28 108 31)" fill="#7a3f1d" />
    <path d="M124 24L140 34L136 36L122 29Z" fill="#f0dfc2" /><circle cx="122" cy="32" r="2.2" fill="#1f130b" />
  </>
);

const Sheep = () => (
  <>
    <Leg x={56} fill="#4a3b33" w={7} /><Leg x={94} fill="#4a3b33" w={7} />
    <g fill="#d8cfbe"><circle cx="52" cy="70" r="16" /><circle cx="72" cy="76" r="16" /><circle cx="94" cy="74" r="16" /></g>
    <g fill="#fffaf0"><circle cx="48" cy="58" r="15" /><circle cx="63" cy="48" r="16" /><circle cx="82" cy="46" r="17" /><circle cx="100" cy="54" r="16" /><circle cx="76" cy="62" r="19" /></g>
    <Leg x={47} y={80} fill="#5a483e" /><Leg x={101} y={80} fill="#5a483e" />
    <path d="M104 42Q108 31 120 34L137 50Q139 60 129 60L116 60Q103 56 104 42Z" fill="#5a483e" />
    <ellipse cx="107" cy="46" rx="4.5" ry="11" transform="rotate(24 107 46)" fill="#3f312a" />
    <circle cx="111" cy="35" r="8" fill="#fffaf0" /><circle cx="121" cy="45" r="2.2" fill="#fff" /><circle cx="121.5" cy="45" r="1.2" fill="#1b1410" />
  </>
);

const Poultry = () => (
  <>
    <path d="M70 90L67 111M84 90L85 111M59 111H75M78 111H94" fill="none" stroke="#e59a1c" strokeWidth="4" strokeLinecap="round" />
    <path d="M44 62Q20 48 26 22Q34 34 40 32Q36 20 46 14Q52 36 66 48Z" fill="#23483a" />
    <path d="M36 48Q60 58 82 48Q92 42 94 28Q102 14 114 23Q120 29 117 46Q121 94 78 96Q44 94 36 48Z" fill="#c8501f" />
    <path d="M41 66Q74 92 117 62Q114 95 78 96Q48 94 41 66Z" fill="#9f3a14" />
    <path d="M55 61Q76 56 95 64Q92 85 74 83Q60 79 55 61Z" fill="#e88a2e" />
    <path d="M64 67Q78 66 88 69M68 74Q78 74 84 76" fill="none" stroke="#b95e17" strokeWidth="2.5" strokeLinecap="round" />
    <g fill="#d8232a"><circle cx="99" cy="18" r="6" /><circle cx="107" cy="14" r="6.5" /><circle cx="115" cy="18" r="5.5" /><ellipse cx="117" cy="47" rx="4.5" ry="7" /></g>
    <path d="M117 29L131 36L117 40Z" fill="#f2b32b" /><circle cx="109" cy="30" r="2.6" fill="#1f130b" />
  </>
);

const Fish = () => (
  <>
    <path d="M38 64L8 42Q18 64 8 88Z" fill="#33505c" />
    <path d="M54 48Q84 24 112 46Z" fill="#33505c" />
    <path d="M30 64Q60 40 108 42Q146 44 151 62Q146 82 108 84Q60 86 30 64Z" fill="#52737f" />
    <path d="M36 67Q90 74 151 63Q146 82 108 84Q62 86 36 67Z" fill="#c9d8d3" />
    <path d="M104 66Q92 84 82 90Q86 74 92 65Z" fill="#33505c" />
    <path d="M116 46Q108 62 116 80" fill="none" stroke="#33505c" strokeWidth="2.5" />
    <path d="M146 58Q156 44 150 34M147 62Q158 58 158 48M146 70Q156 78 150 92M141 74Q144 88 136 96" fill="none" stroke="#33505c" strokeWidth="2.5" strokeLinecap="round" />
    <circle cx="133" cy="56" r="4" fill="#fff" /><circle cx="134" cy="56" r="2.2" fill="#14252c" />
  </>
);

const Rabbit = () => (
  <>
    <circle cx="42" cy="88" r="10" fill="#fff" />
    <path d="M44 92Q42 56 78 56Q104 58 110 84Q112 110 94 112L58 112Q44 110 44 92Z" fill="#b9a48c" />
    <path d="M50 98Q50 78 68 78Q86 80 84 104L82 112L58 112Q50 108 50 98Z" fill="#9b8469" />
    <ellipse cx="100" cy="109" rx="12" ry="4" fill="#d9c9b4" />
    <path d="M100 56Q84 30 90 10Q104 18 108 52Z" fill="#9b8469" /><path d="M108 54Q102 22 114 8Q124 24 118 54Z" fill="#b9a48c" />
    <path d="M110 48Q107 26 114 15Q119 28 115 48Z" fill="#e9b9a6" />
    <ellipse cx="112" cy="66" rx="19" ry="16" fill="#b9a48c" /><ellipse cx="121" cy="73" rx="9" ry="7" fill="#e6d9c7" />
    <circle cx="115" cy="62" r="2.8" fill="#241b16" /><circle cx="130" cy="69" r="2.4" fill="#c46a5c" />
  </>
);

const Maize = () => (
  <>
    <path d="M32 6Q45 14 44 36Q42 54 32 58Q22 54 20 36Q19 14 32 6Z" fill="#f6bd2f" />
    <path d="M32 6Q45 14 44 36Q42 54 32 58Z" fill="#e09d17" />
    <path d="M24 18H40M22 26H42M21 34H43M28 9V50M36 9V50" stroke="#b97a0c" strokeWidth="1.4" fill="none" />
    <path d="M32 61Q8 54 11 24Q24 32 32 61Z" fill="#5c9a3c" /><path d="M32 61Q56 54 53 26Q40 34 32 61Z" fill="#3c7a2f" />
  </>
);
const Tomato = () => (
  <>
    <path d="M32 18Q56 10 58 34Q56 58 32 58Q8 58 6 34Q8 10 32 18Z" fill="#dd3b26" />
    <path d="M57 30Q58 58 32 58Q14 58 8 44Q36 56 57 30Z" fill="#b32718" />
    <ellipse cx="18" cy="29" rx="5" ry="3" transform="rotate(-35 18 29)" fill="#f58a72" />
    <path d="M32 6L34 17L47 14L38 22L42 31L32 24L22 31L26 22L17 14L30 17Z" fill="#3c7a2f" />
  </>
);
const Cassava = () => (
  <>
    <path d="M32 22V4M32 12L18 5M32 12L46 5M32 9L24 1M32 9L40 1" stroke="#4d8b35" strokeWidth="4" strokeLinecap="round" />
    <path d="M30 20Q6 28 6 56Q20 56 32 26Z" fill="#8a5631" /><path d="M34 20Q58 28 58 56Q44 56 32 26Z" fill="#6f4224" />
    <path d="M25 20H39Q42 46 32 62Q22 46 25 20Z" fill="#a56a3e" />
    <path d="M28 34H33M30 43H36M14 42L18 45M46 45L51 42" stroke="#5a341b" strokeWidth="2" strokeLinecap="round" />
  </>
);
const Yam = () => (
  <>
    <path d="M10 40Q8 18 28 14Q50 10 56 24Q62 42 44 50Q18 60 10 40Z" fill="#7b5134" />
    <path d="M10 40Q34 48 58 32Q58 44 44 50Q18 60 10 40Z" fill="#5d3a23" />
    <ellipse cx="52" cy="27" rx="7" ry="10" transform="rotate(-18 52 27)" fill="#fbf0d8" />
    <path d="M18 28L23 30M30 21L35 23M24 40L29 41" stroke="#4a2c19" strokeWidth="2" strokeLinecap="round" />
  </>
);
const Pepper = () => (
  <>
    <path d="M22 18Q36 10 42 24Q46 44 22 60Q26 44 18 32Q14 22 22 18Z" fill="#e4572a" />
    <path d="M42 24Q46 44 22 60Q36 42 34 18Q40 17 42 24Z" fill="#b93a16" />
    <path d="M20 20Q28 10 40 18Q32 24 20 20ZM29 15Q30 6 38 4" fill="#3c7a2f" stroke="#3c7a2f" strokeWidth="4" strokeLinecap="round" />
  </>
);
const Plantain = () => (
  <>
    <path d="M14 8Q2 40 34 58Q40 58 40 53Q20 38 22 9Z" fill="#d9a520" /><path d="M24 8Q18 38 46 53Q52 52 51 47Q32 34 32 9Z" fill="#f0c238" />
    <path d="M34 9Q32 30 55 42Q61 40 59 35Q44 26 42 10Z" fill="#8fae3a" /><path d="M12 9Q28 0 44 10L41 14Q28 8 15 14Z" fill="#5b4a24" />
  </>
);
const Basket = () => (
  <>
    <path d="M20 30Q22 8 32 20Q42 8 44 30Z" fill="#4d8b35" /><circle cx="20" cy="28" r="8" fill="#dd3b26" /><circle cx="44" cy="28" r="8" fill="#f6bd2f" />
    <path d="M6 32H58L51 58H13Z" fill="#b87a3d" /><path d="M9 42H55M11 50H53M22 32L24 58M42 32L40 58" stroke="#8a5525" strokeWidth="2.5" />
    <rect x="4" y="29" width="56" height="7" rx="3.5" fill="#8a5525" />
  </>
);

const ANIMALS = { cattle: Cattle, goat: Goat, sheep: Sheep, poultry: Poultry, fish: Fish, rabbit: Rabbit };
const CROPS = { maize: Maize, tomato: Tomato, cassava: Cassava, yam: Yam, pepper: Pepper, plantain: Plantain, basket: Basket };

// Words people type for a species or a product, matched as whole words.
const KEYWORDS = [
  ['cattle', 'cattle|cows?|bulls?|calf|calves|ox|oxen|beef|milk'],
  ['goat', 'goats?|kids?'],
  ['sheep', 'sheep|rams?|ewes?|lambs?|mutton'],
  ['poultry', 'poultry|chickens?|hens?|broilers?|layers?|cockerels?|noilers?|turkeys?|ducks?|guinea|eggs?|birds?'],
  ['fish', 'fish|catfish|tilapia'],
  ['rabbit', 'rabbits?'],
  ['maize', 'maize|corn|sorghum|millet'],
  ['tomato', 'tomato|tomatoes'],
  ['cassava', 'cassava|garri'],
  ['yam', 'yams?|potato|potatoes|cocoyam'],
  ['pepper', 'peppers?|chil+i(es)?'],
  ['plantain', 'plantains?|bananas?'],
].map(([kind, words]) => [kind, new RegExp(`\\b(${words})\\b`, 'i')]);

/** The drawing that suits a name such as "Live goats"; a basket if none does. */
export const artKind = (name) => KEYWORDS.find(([, words]) => words.test(name || ''))?.[0] || 'basket';

/** Decorative: the name is always written beside it. */
export function FarmArt({ kind, className = '' }) {
  const Animal = ANIMALS[kind];
  const Drawing = Animal || CROPS[kind] || Basket;
  return (
    <svg className={'farm-art ' + className} viewBox={Animal ? '0 0 160 120' : '0 0 64 64'} aria-hidden="true" focusable="false">
      <Drawing />
    </svg>
  );
}

export function LogoMark() {
  return (
    <svg className="logo-mark" viewBox="0 0 48 48" aria-hidden="true" focusable="false">
      <rect width="48" height="48" rx="14" fill="#1d6a37" /><circle cx="33" cy="16" r="7" fill="#f9c23c" />
      <path d="M0 34Q14 26 27 32T48 30V34Q48 48 34 48H14Q0 48 0 34Z" fill="#8cc152" />
      <path d="M22 38V20M22 27Q10 27 10 16Q21 16 22 27ZM22 24Q23 15 32 15Q32 24 22 24Z" fill="#fff" stroke="#fff" strokeWidth="2.5" strokeLinejoin="round" />
    </svg>
  );
}

const Placed = ({ of: Drawing, x, y, s = 1, flip }) => (
  <g transform={`translate(${flip ? x + 160 * s : x} ${y}) scale(${flip ? -s : s} ${s})`}>
    <ellipse cx="80" cy="113" rx="52" ry="5" fill="#0d2a12" opacity=".22" /><Drawing />
  </g>
);

const Stalk = ({ x, y, s = 1 }) => (
  <g transform={`translate(${x} ${y}) scale(${s})`}>
    <path d="M0 0V-92" stroke="#3f7d2c" strokeWidth="6" strokeLinecap="round" />
    <path d="M0-18Q-34-30-38-62Q-12-54 0-18ZM0-40Q-28-56-28-84Q-6-74 0-40Z" fill="#5c9a3c" />
    <path d="M0-26Q34-40 38-70Q12-62 0-26ZM0-52Q26-66 26-92Q6-84 0-52Z" fill="#3c7a2f" />
    <path d="M5-34Q18-44 16-64Q4-58 5-34Z" fill="#f6bd2f" />
    <path d="M0-90L-8-108M0-90V-112M0-90L8-108" stroke="#e0b04a" strokeWidth="4" strokeLinecap="round" />
  </g>
);

/** The farm: hills, ploughed field, barn, acacia and grazing animals. */
export function FarmScene({ className = '' }) {
  return (
    <svg className={'farm-scene ' + className} viewBox="0 0 1440 400" preserveAspectRatio="xMidYMax slice" aria-hidden="true" focusable="false">
      <circle className="sc-glow" cx="1200" cy="136" r="74" /><circle className="sc-sun" cx="1200" cy="136" r="52" />
      <path className="sc-far" d="M0 150Q180 86 400 136T820 120T1160 126T1440 96V400H0Z" />
      <path className="sc-mid" d="M0 210Q260 130 600 190T1440 164V400H0Z" />
      <path className="sc-soil" d="M0 236Q250 168 560 214L700 262L380 330L0 330Z" />
      <path className="sc-rows" d="M60 212L0 262M150 194L20 330M240 188L130 330M330 188L250 330M420 194L380 330M500 203L520 304" />
      {[[86, 222], [170, 208], [256, 204], [344, 206], [430, 214]].map(([x, y]) => <Stalk key={x} x={x} y={y + 16} s={0.42} />)}

      <path d="M884 214Q890 160 880 120M886 160Q912 140 930 118" fill="none" stroke="#6b4a2c" strokeWidth="11" strokeLinecap="round" />
      <path className="sc-tree" d="M790 112Q800 78 850 80Q890 52 930 76Q984 74 992 108Q960 124 890 116Q830 126 790 112Z" />
      <path className="sc-tree-dark" d="M790 112Q850 104 992 108Q960 124 890 116Q830 126 790 112Z" />

      <rect x="1176" y="104" width="44" height="116" fill="#c9d3d0" /><rect x="1200" y="104" width="20" height="116" fill="#a7b5b1" /><path d="M1172 106Q1198 74 1224 106Z" fill="#8a9a96" />
      <path d="M1026 222V152L1092 108L1158 152V222Z" fill="#b2432a" /><path d="M1092 108L1158 152V222H1092Z" fill="#8f311c" />
      <path d="M1016 156L1092 102L1168 156" fill="none" stroke="#f4ead8" strokeWidth="9" strokeLinejoin="round" />
      <path d="M1068 222V170H1116V222ZM1068 170L1116 222M1116 170L1068 222" fill="#7a2715" stroke="#f4ead8" strokeWidth="4" />

      <path className="sc-near" d="M0 290Q360 226 760 262T1440 226V400H0Z" />
      <g className="sc-fence"><path d="M560 262V226M640 262V222M720 264V224M800 266V226M880 266V226M960 262V222M1040 258V218M1120 252V212M1200 246V206M1280 240V200M1360 236V196M1430 232V192" /><path d="M540 238Q900 246 1440 206M540 252Q900 260 1440 220" /></g>

      <Placed of={Cattle} x={680} y={206} s={1.22} />
      <Placed of={Sheep} x={930} y={244} s={0.86} flip />
      <Placed of={Goat} x={520} y={256} s={0.92} flip />
      <path className="sc-front" d="M0 372Q420 330 820 366T1440 340V400H0Z" />
      <Placed of={Poultry} x={860} y={312} s={0.6} /><Placed of={Poultry} x={640} y={326} s={0.5} flip />
      <Placed of={Cattle} x={1130} y={224} s={1.08} flip /><Placed of={Rabbit} x={1340} y={308} s={0.5} flip />
      {[[34, 392, 1.5], [118, 404, 1.25], [206, 398, 1.4], [300, 408, 1.15], [386, 404, 1]].map(([x, y, s]) => <Stalk key={x} x={x} y={y} s={s} />)}
    </svg>
  );
}

/** One plant at three moments: planted, growing, ready. */
export function GrowthArt({ stage }) {
  return (
    <svg className="farm-art" viewBox="0 0 200 150" aria-hidden="true" focusable="false">
      <path d="M0 116Q50 106 100 116T200 116V150H0Z" fill="#7a4323" /><path d="M0 132Q50 124 100 132T200 132V150H0Z" fill="#5d3018" />
      {[50, 100, 150].map((x) => (stage === 0 ? (
        <path key={x} d={`M${x} 114V98M${x} 102Q${x - 16} 100 ${x - 16} 86Q${x - 2} 88 ${x} 102ZM${x} 100Q${x + 14} 98 ${x + 15} 84Q${x + 2} 86 ${x} 100Z`} fill="#5c9a3c" stroke="#3c7a2f" strokeWidth="2.5" />
      ) : stage === 1 ? <path key={x} d={`M${x} 116V58M${x} 98Q${x - 24} 90 ${x - 24} 68Q${x - 4} 74 ${x} 98ZM${x} 92Q${x + 24} 84 ${x + 24} 62Q${x + 4} 68 ${x} 92ZM${x} 76Q${x - 16} 66 ${x - 14} 48Q${x + 2} 56 ${x} 76Z`} fill="#5c9a3c" stroke="#3c7a2f" strokeWidth="3" />
        : <Stalk key={x} x={x} y={118} s={0.92} />))}
    </svg>
  );
}
