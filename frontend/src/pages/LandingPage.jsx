import { useState } from 'react';
import { Link } from 'react-router-dom';
import DemoModal from '../components/DemoModal';
import { FarmArt, FarmScene, GrowthArt, LogoMark } from '../components/FarmArt';
import ThemeToggle from '../components/ThemeToggle';
import TryDemoButtons from '../components/TryDemoButtons';
import '../styles/landing.css';

const NAV = [
  ['#livestock', 'Livestock'],
  ['#crops', 'Crops'],
  ['#market', 'Marketplace'],
  ['#payments', 'Payments'],
  ['#tools', 'Farm tools'],
];

const ANIMALS = [
  { kind: 'cattle', name: 'Cattle', breeds: 'White Fulani, Sokoto Gudali' },
  { kind: 'goat', name: 'Goats', breeds: 'West African Dwarf, Red Sokoto' },
  { kind: 'sheep', name: 'Sheep', breeds: 'Yankasa, Balami, Uda' },
  { kind: 'poultry', name: 'Poultry', breeds: 'Broilers, layers, Noilers' },
  { kind: 'fish', name: 'Fish', breeds: 'Catfish, tilapia' },
  { kind: 'rabbit', name: 'Rabbits', breeds: 'New Zealand White, Chinchilla' },
];

const STAGES = [
  ['Planted', 'Save the planting date and the farm it is on.'],
  ['Growing', 'See what is in the ground on every farm.'],
  ['Harvested', 'Record the yield as soon as it comes in.'],
];

const CROPS = [
  ['maize', 'Maize'], ['cassava', 'Cassava'], ['yam', 'Yam'],
  ['tomato', 'Tomatoes'], ['pepper', 'Peppers'], ['plantain', 'Plantain'],
];

// The same listings the live demo starts with (DemoService on the backend).
const STALLS = [
  { kind: 'goat', name: 'Live goats', note: 'West African Dwarf, 8-12 months', price: '₦65,000', unit: 'head' },
  { kind: 'tomato', name: 'Fresh tomatoes', note: 'Firm Roma tomatoes', price: '₦2,500', unit: 'kg' },
  { kind: 'maize', name: 'Yellow maize', note: 'Dry, cleaned and bagged', price: '₦850', unit: 'kg' },
];

const STEPS = [
  ['The buyer pays', 'Payment goes through Paystack and is held, not handed straight over.'],
  ['The farmer delivers', 'The order is marked as fulfilled and the buyer is asked to check it.'],
  ['The buyer confirms', 'Confirming delivery releases the funds. A reported problem keeps them on hold.'],
];

const TOOLS = [
  ['Weather for each farm', 'Current conditions at the place where your farm is.'],
  ['Stock in the store', 'Grain, fertilizer and produce, counted in kilograms.'],
  ['Money in, money out', 'Expenses and revenue per farm, with your profit worked out.'],
  ['Private to your organisation', 'Cooperatives and farms share the market, never their records.'],
];

export default function LandingPage() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [demoOpen, setDemoOpen] = useState(false);
  const closeMenu = () => setMenuOpen(false);

  return (
    <div className="landing">
      <header>
        <div className="container nav">
          <Link to="/" className="logo"><LogoMark /><span>AgriConnect</span></Link>
          <nav className="nav-links" aria-label="Sections">
            {NAV.map(([href, label]) => <a key={href} href={href}>{label}</a>)}
          </nav>
          <div className="nav-actions">
            <ThemeToggle />
            <Link to="/login" className="btn btn-quiet nav-login">Log in</Link>
            <Link to="/register" className="btn btn-primary nav-register">Get started</Link>
            <button type="button" className="menu" onClick={() => setMenuOpen((open) => !open)} aria-expanded={menuOpen} aria-label="Toggle menu">☰</button>
          </div>
        </div>
        {menuOpen && (
          <nav className="container mobile-menu" aria-label="Menu">
            {NAV.map(([href, label]) => <a key={href} href={href} onClick={closeMenu}>{label}</a>)}
            <Link to="/login">Log in</Link>
            <Link to="/register">Get started</Link>
          </nav>
        )}
      </header>

      <main>
        <section className="hero" id="home">
          <div className="container hero-text">
            <h1>Your crops, your animals and your buyers, together</h1>
            <p>Look after the whole farm in one place, then sell the harvest and the herd to buyers across the market.</p>
            <div className="hero-buttons">
              <Link to="/register" className="btn btn-primary">Get started free</Link>
              <button type="button" className="btn btn-quiet" onClick={() => setDemoOpen(true)}>Watch the demo</button>
            </div>
            <div className="hero-live-demo">
              <span>Or walk around a ready-made farm, no sign-up needed</span>
              <TryDemoButtons />
            </div>
          </div>
          <FarmScene />
        </section>

        <section className="band livestock" id="livestock">
          <div className="container">
            <div className="band-head">
              <h2>Know every herd, flock and pond</h2>
              <p>Record the species, breed, number and health of the animals on each farm. When they are ready, list them for sale by the head.</p>
            </div>
            <ul className="animals">
              {ANIMALS.map((a) => (
                <li key={a.kind}><div className="paddock"><FarmArt kind={a.kind} /></div><h3>{a.name}</h3><p>{a.breeds}</p></li>
              ))}
            </ul>
          </div>
        </section>

        <section className="band crops" id="crops">
          <div className="container">
            <div className="band-head">
              <h2>Follow each crop from seed to store</h2>
              <p>Every planting has a farm, a date and an expected harvest, so you know what is coming and when.</p>
            </div>
            <ol className="stages">
              {STAGES.map(([name, text], i) => (
                <li key={name}><GrowthArt stage={i} /><h3>{name}</h3><p>{text}</p></li>
              ))}
            </ol>
            <ul className="crop-row" aria-label="Crops you can record">
              {CROPS.map(([kind, name]) => <li key={kind}><FarmArt kind={kind} />{name}</li>)}
              <li className="crop-more">and whatever else you grow</li>
            </ul>
          </div>
        </section>

        <section className="band market" id="market">
          <div className="container">
            <div className="band-head">
              <h2>A market day that never closes</h2>
              <p>Farmers set the price, buyers order what they need, and the stock goes down by itself.</p>
            </div>
            <ul className="stalls">
              {STALLS.map((s) => (
                <li key={s.name} className="stall">
                  <div className="awning" />
                  <div className="stall-art"><FarmArt kind={s.kind} /></div>
                  <div className="stall-text">
                    <h3>{s.name}</h3><p>{s.note}</p>
                    <p className="price"><strong>{s.price}</strong> per {s.unit}</p>
                  </div>
                </li>
              ))}
            </ul>
            <div className="market-foot"><p>These are example listings from the live demo.</p><TryDemoButtons /></div>
          </div>
        </section>

        <section className="band payments" id="payments">
          <div className="container payments-grid">
            <div className="band-head">
              <h2>Nobody has to trust a stranger with money</h2>
              <p>If the buyer and the farmer cannot agree, the AgriConnect team looks at the order and decides.</p>
            </div>
            <ol className="steps">
              {STEPS.map(([name, text]) => <li key={name}><h3>{name}</h3><p>{text}</p></li>)}
            </ol>
          </div>
        </section>

        <section className="band tools" id="tools">
          <div className="container">
            <div className="band-head"><h2>The rest of the farm office</h2></div>
            <dl className="tool-list">
              {TOOLS.map(([name, text]) => <div key={name}><dt>{name}</dt><dd>{text}</dd></div>)}
            </dl>
          </div>
        </section>

        <section className="closing">
          <div className="container">
            <h2>Bring your farm to the market</h2>
            <p>Free to join, as a farmer or as a buyer.</p>
            <Link to="/register" className="btn btn-sun">Create your account</Link>
          </div>
          <FarmScene />
        </section>
      </main>

      <footer>
        <div className="container footer">
          <div className="logo"><LogoMark /><span>AgriConnect</span></div>
          <nav aria-label="Footer">{NAV.map(([href, label]) => <a key={href} href={href}>{label}</a>)}</nav>
          <p>© 2026 AgriConnect Farm</p>
        </div>
      </footer>

      <DemoModal open={demoOpen} onClose={() => setDemoOpen(false)} />
    </div>
  );
}
