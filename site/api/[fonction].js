// Synchro téléphone ↔ PC ↔ Firefox (voir docs/SYNCHRO_PC.md) :
// POST /api/lier, /api/envoyer, /api/recevoir, /api/proposer, /api/appairer, corps JSON. Chaque appel passe
// tel quel à la fonction SQL du même nom (site/schema.sql), qui vérifie le
// code de liaison. La réponse est la valeur rendue (true, false, objet ou null).
import { neon } from '@neondatabase/serverless';

const sql = neon(process.env.DATABASE_URL);

const APPELS = {
  lier: (c) => ['select lier($1) as r', [c.code]],
  envoyer: (c) => ['select envoyer($1, $2, $3::jsonb, $4::jsonb) as r',
    [c.code, c.appareil, JSON.stringify(c.passages ?? []), c.reglages == null ? null : JSON.stringify(c.reglages)]],
  recevoir: (c) => ['select recevoir($1, $2, $3) as r', [c.code, c.appareil, Number(c.apres) || 0]],
  // Code court de 6 chiffres : le téléphone le propose, le PC l'échange contre le code de liaison.
  proposer: (c) => ['select proposer($1, $2) as r', [c.code, String(c.court ?? '')]],
  appairer: (c) => ['select appairer($1) as r', [c.court]],
};

export default async function handler(req, res) {
  const appel = APPELS[req.query.fonction];
  if (req.method !== 'POST' || !appel) {
    res.status(404).json(null);
    return;
  }
  const corps = typeof req.body === 'string' ? JSON.parse(req.body) : req.body ?? {};
  const f = req.query.fonction;
  const valide = f === 'appairer' ? typeof corps.court === 'string'
    : typeof corps.code === 'string' && (f === 'lier' || f === 'proposer' || typeof corps.appareil === 'string');
  if (!valide) {
    res.status(400).json(null);
    return;
  }
  try {
    const [requete, valeurs] = appel(corps);
    const lignes = await sql.query(requete, valeurs);
    res.status(200).json(lignes[0]?.r ?? null);
  } catch (e) {
    console.error(e);
    res.status(500).json(null);
  }
}
