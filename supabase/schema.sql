-- Discipline : synchro téléphone ↔ PC ↔ Firefox (voir docs/SYNCHRO_PC.md).
-- Les tables sont fermées au public (RLS sans politique) : tout passe par les
-- fonctions ci-dessous, qui exigent le code de liaison tiré par le téléphone.

create extension if not exists pgcrypto with schema extensions;

-- Empreinte du code de liaison (une seule ligne).
create table if not exists liaison (
  id int primary key default 1 check (id = 1),
  empreinte text not null,
  cree timestamptz not null default now()
);

-- Le réglage du téléphone, tel quel (une seule ligne).
create table if not exists reglages (
  id int primary key default 1 check (id = 1),
  contenu jsonb not null,
  maj timestamptz not null default now()
);

-- Passages de chaque appareil. « version » change à chaque écriture : un
-- passage en cours renvoyé avec une fin plus tardive est relu par les autres.
create sequence if not exists passages_version;
create table if not exists passages (
  appareil text not null,
  cle text not null,
  debut bigint not null,
  fin bigint not null,
  version bigint not null default nextval('passages_version'),
  primary key (appareil, cle, debut)
);
create index if not exists passages_par_version on passages (version);

alter table liaison enable row level security;
alter table reglages enable row level security;
alter table passages enable row level security;

create or replace function lie(code text) returns boolean
language sql stable security definer set search_path = public, extensions as $$
  select exists (select 1 from liaison where empreinte = encode(digest(code, 'sha256'), 'hex'));
$$;

-- Le téléphone enregistre son code la première fois ; rend vrai si le code est le bon.
create or replace function lier(code text) returns boolean
language plpgsql security definer set search_path = public, extensions as $$
begin
  if length(code) < 16 then
    return false;
  end if;
  insert into liaison (empreinte) values (encode(digest(code, 'sha256'), 'hex'))
    on conflict (id) do nothing;
  return lie(code);
end $$;

-- passages : [{cle, debut, fin}] ; reglages : null s'il n'a pas changé.
create or replace function envoyer(code text, appareil text, passages jsonb, reglages jsonb)
returns boolean
language plpgsql security definer set search_path = public, extensions as $$
begin
  if not lie(code) then
    return false;
  end if;
  insert into public.passages as p (appareil, cle, debut, fin)
    select envoyer.appareil, x->>'cle', (x->>'debut')::bigint, (x->>'fin')::bigint
    from jsonb_array_elements(coalesce(envoyer.passages, '[]'::jsonb)) x
    on conflict (appareil, cle, debut) do update
      set fin = greatest(p.fin, excluded.fin), version = nextval('passages_version');
  if envoyer.reglages is not null then
    insert into public.reglages (id, contenu, maj) values (1, envoyer.reglages, now())
      on conflict (id) do update set contenu = excluded.contenu, maj = now();
  end if;
  return true;
end $$;

-- Passages des autres appareils écrits depuis « apres » (35 derniers jours au
-- plus), et le réglage du téléphone. null si le code est faux.
create or replace function recevoir(code text, appareil text, apres bigint)
returns jsonb
language plpgsql stable security definer set search_path = public, extensions as $$
declare
  depuis bigint := (extract(epoch from now()) * 1000)::bigint - 35::bigint * 86400000;
begin
  if not lie(code) then
    return null;
  end if;
  return jsonb_build_object(
    'passages', coalesce((
      select jsonb_agg(jsonb_build_object('appareil', p.appareil, 'cle', p.cle,
               'debut', p.debut, 'fin', p.fin) order by p.version)
      from public.passages p
      where p.version > recevoir.apres and p.appareil <> recevoir.appareil and p.fin > depuis), '[]'::jsonb),
    'version', (select coalesce(max(version), 0) from public.passages),
    'reglages', (select contenu from public.reglages where id = 1),
    'reglagesMaj', (select (extract(epoch from maj) * 1000)::bigint from public.reglages where id = 1));
end $$;

revoke all on function lie(text) from public, anon, authenticated;
grant execute on function lier(text) to anon;
grant execute on function envoyer(text, text, jsonb, jsonb) to anon;
grant execute on function recevoir(text, text, bigint) to anon;
