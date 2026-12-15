// Próxima función: a la izquierda la cuenta regresiva al 1 de febrero de 2027 (reencuentro en Tunja),
// a la derecha las fotos del repositorio, una nueva cada media hora. Paleta de "Cinco meses".
const M = Modifier, P = ColorProvider, { Normal, Medium, SemiBold, Bold } = FontWeight, middle = Alignment.CenterVertically, center = Alignment.CenterHorizontally;
const K = {
  ground: P("#3B0F1C", "#14060A"), ink: P("#F6ECDC", "#F6ECDC"), soft: P("#D9C6AE", "#C9B69E"), gold: P("#D4AD62", "#D4AD62"),
  paper: P("#F3E7D2", "#E9DAC0"), vino: P("#5A1A2C", "#5A1A2C"), meta: P("#6B3A44", "#6B3A44"), rose: P("#8B2C45", "#8B2C45"), track: P("#DDC9A6", "#CDB893"),
};
const SERIF = FontFamily.Serif;
const BOG = "America/Bogota", META = Date.parse("2027-02-01T00:00:00-05:00"), SALIDA = Date.parse("2026-06-24T11:00:00-05:00"), HALF = 1800000;
const FOTOS = [["Tunja, Boyacá", "donde empezó todo"], ["Tunja, Boyacá", "nuestro frío"], ["De viaje", "contigo a donde sea"], ["Puente de Boyacá", "mi independencia"], ["De viaje", "perdernos juntos"],
  ["Lago de Tota, Boyacá", "mi llanera"], ["Tunja, Boyacá", "mi Quijote y su Sancho"], ["Iza, Boyacá", "mi Pastusita"], ["Del Llano a la Sierra", "cinco meses"]];
const fotoUrl = i => "https://raw.githubusercontent.com/ferchoobarba/cinco-meses/main/fotos/" + (i + 1) + ".jpg";

// DATES, from start.js as they are
const DAY = 86400000;
const dayAt = (year, month, day) => Date.UTC(year, month - 1, day) / DAY;
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };
const dayOf = (when, zone) => {
  if (typeof when === "string" && /^\d{4}-\d{2}-\d{2}([T ][\d:.]+)?$/.test(when)) return dayAt(+when.slice(0, 4), +when.slice(5, 7), +when.slice(8, 10));
  if (typeof when === "number" && Math.abs(when) < 1e7) return when;
  const date = new Date(typeof when === "number" && when >= 1e9 && when < 4e9 ? when * 1000 : when ?? NaN), p = {};
  if (isNaN(date)) return NaN;
  for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric" }).formatToParts(date)) p[type] = +value;
  return dayAt(p.year, p.month, p.day);
};
const share = (part, whole) => (!(whole > 0) || !(part > 0) ? 0 : part >= whole ? 100 : Math.min(Math.max(Math.round(part / whole * 100), 1), 99));
const DIA_META = dayAt(2027, 2, 1), DIA_SALIDA = dayOf(SALIDA, BOG), ESPERA = DIA_META - DIA_SALIDA;

const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, fontFamily: SERIF, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });

const estado = now => {
  const ms = META - now, days = Math.floor(ms / DAY), pasados = Math.min(ESPERA, Math.max(0, dayOf(now, BOG) - DIA_SALIDA));
  return { counting: ms > 0, days, today: DIA_META === dayOf(now, BOG), done: pasados / ESPERA, pct: share(pasados, ESPERA), foto: Math.floor(now / HALF) % FOTOS.length };
};

// The count: the days large, under them the hours, minutes and seconds, which tick on the phone.
const cuenta = (s, tw, most, labels) => {
  const cs = Math.max(15, Math.min(most >= 56 ? 28 : 20, Math.floor(tw / 5)));
  if (!s.counting) return [
    say(s.today ? "¡Hoy!" : "Juntos", most, Bold, K.vino, M, { autoSize: TextAutoSize.StepBased({ minFontSize: 20, maxFontSize: most }) }),
    say(s.today ? "es el día" : "otra vez", 15, Medium, K.vino), labels ? say("1 de febrero", 13, Normal, K.meta) : null];
  return [
    Row({ verticalAlignment: Alignment.Bottom, horizontalArrangement: Arrangement.spacedBy(6) },
      say(s.days, most, Bold, K.vino, M.weight(1, false), { fontFeatureSettings: "tnum", autoSize: TextAutoSize.StepBased({ minFontSize: 20, maxFontSize: most }) }),
      say(s.days === 1 ? "día" : "días", 15, Medium, K.vino, M.padding({ bottom: 4 }))),
    Chronometer({ base: META - s.days * DAY, countDown: true, color: K.vino, fontSize: cs, fontWeight: SemiBold, fontFamily: SERIF }),
    labels ? say(tw >= 125 ? "horas · min · seg" : "h · min · s", 13, Normal, K.meta) : null];
};

// The ticket: cream paper, a perforation with 2 notches between the count and the stub.
const dashes = n => Row(M.weight(1).padding({ horizontal: 4 }), { horizontalArrangement: Arrangement.SpaceBetween, verticalAlignment: middle }, Array.from({ length: Math.max(2, n) }, () => Box(M.size(4, 1.5).background(K.track))));
const perf = w => Row(M.fillMaxWidth().height(16), { verticalAlignment: middle },
  Box(M.size(8, 16).background(K.ground, RoundedCornerShape({ topEnd: 8, bottomEnd: 8 }))), dashes(Math.floor((w - 24) / 9)), Box(M.size(8, 16).background(K.ground, RoundedCornerShape({ topStart: 8, bottomStart: 8 }))));
const bar = s => Box(M.fillMaxWidth().height(6).clip(CircleShape).background(K.track).semantics({ contentDescription: s.pct + "% de la espera" }), Box(M.fillMaxWidth(s.done).fillMaxHeight().background(K.vino)));
const boleto = (s, m, tw, opts) => Column(m.background(K.paper, RoundedCornerShape(14)),
  Column(M.weight(1).fillMaxWidth().padding({ horizontal: 12, vertical: opts.most <= 28 ? 4 : 8 }), { verticalArrangement: Arrangement.spacedBy(2, Alignment.CenterVertically) },
    opts.title ? say("Próxima función", 13, SemiBold, K.meta) : null, cuenta(s, tw - 24, opts.most, opts.labels)),
  opts.stub ? perf(tw) : null,
  opts.stub ? Column(M.fillMaxWidth().padding({ horizontal: 12, top: 2, bottom: 10 }), { verticalArrangement: Arrangement.spacedBy(6) },
    say(s.counting ? "Un día menos" : "Llegó el día", 15, SemiBold, K.rose, M, { maxLines: 2 }), bar(s), say(s.pct + "% del camino", 13, Normal, K.meta, M, { maxLines: 2 })) : null);

// The photo, framed in cream like the page's.
const foto = (s, pw, ph) => Box(M.size(pw, ph).background(K.paper, RoundedCornerShape(12)).padding(4),
  Image(fotoUrl(s.foto), M.size(pw - 8, ph - 8).clip(RoundedCornerShape(9)), { contentScale: ContentScale.Crop, contentDescription: "Foto: " + FOTOS[s.foto][0] }));

widget = {
  initialState: {}, refreshMinutes: 360,
  timeline(ctx) {   // a new photo each half hour; the days go down on the half hour too (midnight in Colombia)
    const at = Math.floor(ctx.now / HALF);
    return Array.from({ length: 26 }, (_, i) => ({ at: (at + i + 1) * HALF + 1000, state: {} }));
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, E = 16, s = estado(ctx.now), w = W - 2 * E, h = H - 2 * E;
    const root = content => Surface({ color: K.ground, contentColor: K.ink }, content);
    if (f === "wide" || f === "large") {   // the count on the left, the photo on the right
      const pw = Math.round((w - 12) * 0.3), tw = w - 12 - pw, large = f === "large", flat = h < 130;
      return root(Row(M.fillMaxSize().padding(E), { horizontalArrangement: Arrangement.spacedBy(12) },
        Column(M.weight(1).fillMaxHeight(), { verticalArrangement: Arrangement.spacedBy(10) },
          large ? say("Próxima función", tw >= 150 ? 17 : 15, SemiBold, K.gold, M, { maxLines: 2 }) : null,
          large ? say(tw >= 150 ? "1 de febrero de 2027" : "1 feb 2027", 13, Normal, K.soft) : null,
          boleto(s, M.weight(1).fillMaxWidth(), tw, { title: !large && !flat && tw >= 140, most: large ? 64 : flat ? 28 : 48, labels: !flat, stub: large && h >= 300 })),
        foto(s, pw, h)));
    }
    // Small and tall: the photo above, the count below.
    const tall = f === "tall", ph = Math.round((h - (tall ? 12 : 8)) * 0.3);
    return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(tall ? 12 : 8) },
      foto(s, w, ph),
      boleto(s, M.weight(1).fillMaxWidth(), w, { title: tall && h >= 300 && w >= 130, most: tall ? 48 : h < 150 ? 28 : 34, labels: tall && h >= 300, stub: tall && h >= 330 })));
  },
};
