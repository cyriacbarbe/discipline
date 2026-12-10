-- Discipline : synchro téléphone ↔ PC ↔ Firefox (voir docs/SYNCHRO_PC.md).
-- Base Neon du projet Vercel « site ». Seule l'API (site/api/) s'y connecte, et
-- elle ne fait qu'appeler les fonctions ci-dessous, qui exigent le code de
-- liaison tiré par le téléphone.

create extension if not exists pgcrypto;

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

create or replace function lie(code text) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from liaison where empreinte = encode(digest(code, 'sha256'), 'hex'));
$$;

-- Le téléphone enregistre son code la première fois ; rend vrai si le code est le bon.
create or replace function lier(code text) returns boolean
language plpgsql security definer set search_path = public as $$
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
language plpgsql security definer set search_path = public as $$
begin
  if not lie(code) then
    return false;
  end if;
  insert into public.passages as p (appareil, cle, debut, fin)
    select envoyer.appareil, x->>'cle', (x->>'debut')::bigint, (x->>'fin')::bigint
    from jsonb_array_elements(coalesce(envoyer.passages, '[]'::jsonb)) x
    on conflict on constraint passages_pkey do update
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
language plpgsql stable security definer set search_path = public as $$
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

-- Appairage par code court : le téléphone propose un code de 6 chiffres
-- valable 10 minutes ; le PC qui le tape reçoit le code de liaison. Un seul
-- code à la fois, effacé une fois servi ; 5 essais faux l'annulent.
create table if not exists appairage (
  id int primary key default 1 check (id = 1),
  court text not null,
  code text not null,
  expire timestamptz not null,
  essais int not null default 0
);

create or replace function proposer(code text, court text) returns boolean
language plpgsql security definer set search_path = public as $$
begin
  if not lie(code) or court !~ '^[0-9]{6}$' then
    return false;
  end if;
  insert into appairage (court, code, expire) values (court, code, now() + interval '10 minutes')
    on conflict (id) do update set court = excluded.court, code = excluded.code,
      expire = excluded.expire, essais = 0;
  return true;
end $$;

create or replace function appairer(court text) returns text
language plpgsql security definer set search_path = public as $$
declare
  a appairage;
begin
  select * into a from appairage where id = 1 for update;
  if a is null then
    return null;
  end if;
  if a.expire < now() then
    delete from appairage;
    return null;
  end if;
  if a.court <> appairer.court then
    if a.essais >= 4 then
      delete from appairage;
    else
      update appairage set essais = essais + 1;
    end if;
    return null;
  end if;
  delete from appairage;
  return a.code;
end $$;
