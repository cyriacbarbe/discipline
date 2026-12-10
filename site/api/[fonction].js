// Synchro téléphone ↔ PC ↔ Firefox (voir docs/SYNCHRO_PC.md) :
// POST /api/lier, /api/envoyer, /api/recevoir, corps JSON. Chaque appel passe
// tel quel à la fonction SQL du même nom (site/schema.sql), qui vérifie le
// code de liaison. La réponse est la valeur rendue (true, false, objet ou null).
import { neon } from '@neondatabase/serverless';

const sql = neon(process.env.DATABASE_URL);

const APPELS = {
  lier: (c) => ['select lier($1) as r', [c.code]],
  envoyer: (c) => ['select envoyer($1, $2, $3::jsonb, $4::jsonb) as r',
    [c.code, c.appareil, JSON.stringify(c.passages ?? []), c.reglages == null ? null : JSON.stringify(c.reglages)]],
  recevoir: (c) => ['select recevoir($1, $2, $3) as r', [c.code, c.appareil, Number(c.apres) || 0]],
};

export default async function handler(req, res) {
  const appel = APPELS[req.query.fonction];
  if (req.method !== 'POST' || !appel) {
    res.status(404).json(null);
    return;
  }
  const corps = typeof req.body === 'string' ? JSON.parse(req.body) : req.body ?? {};
  if (typeof corps.code !== 'string' || (req.query.fonction !== 'lier' && typeof corps.appareil !== 'string')) {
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
