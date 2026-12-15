Hola Claude. Quiero un widget de Android para mi pantalla de inicio. Ya está diseñado y probado por mi novio: NO lo diseñes de nuevo. Usa exactamente el código de abajo (widget.js y widget.json), corre las comprobaciones y publícalo para que yo lo agregue a mi pantalla de inicio. No cambies colores, textos, fechas ni fotos.

Qué hace: cuenta regresiva al 1 de febrero de 2027 (reencuentro en Tunja, Colombia) con días, horas, minutos y segundos, una ruta de vuelo Santa Cruz → Tunja con un avión, y a un lado una foto que cambia cada media hora. Las fotos se cargan del repositorio público de GitHub ferchoobarba/cinco-meses (host: raw.githubusercontent.com).

widget.json:
```json
{"harness": "2.0", "platform": "android", "name": "Próxima función", "prompt": "Un widget para el teléfono Android de la cuenta regresiva hasta el 1 de febrero (viaje a Colombia) que tengo en mi repositorio. Ya tiene una paleta de colores y una temática definida: replicarla y hacerla bonita para Android. Change: Que se vean las fotos que se subieron a ese repositorio (que se cambien cada media hora), en la parte derecha; en la parte izquierda el conteo regresivo de días, horas y minutos para que se cumpla el reencuentro (viaje). Change: Ahora mismo está muy simple. Por ejemplo, podría estar tal como se ve la animación del avión despegando, una línea, el tema de cuántos días faltan. Busca que sea más bonito. Las imágenes se ven muy recortadas: ensanchar un poco más, ya no una proporción de 70-30, sino 40-60 o ver que se vea bien. Mucha más animación, más profesional. Change: Así se ve en mi celular, busca cómo organizar y mejorar para que se vea correctamente bien, que se vea más profesional y no se corte la fotografía.",
 "look": {"level": 3, "style": "Ruta de vuelo", "manner": true, "idea": "Cuánto falta para el reencuentro, con sus fotos", "hero": "Una ruta punteada en arco de Santa Cruz a Tunja con el avión en el punto de la espera, debajo los días grandes y horas, minutos y segundos que corren, una barra que avanza sola; a la derecha una foto del repositorio entera, en un marco crema de su propia forma, nueva cada media hora", "archetype": "picture", "palette": "degradado vino #4A1424 a #1A060D, oro #D4AD62, crema #F6ECDC y marco #F3E7D2, como la página", "type": "serif, el número en negrita 40 a 64, rótulos 13 a 17"},
 "hosts": ["raw.githubusercontent.com"], "connector": null,
 "updates": [{"kind": "clock", "origin": "asked", "words": "cada media hora", "every": 30}, {"kind": "clock", "origin": "asked", "words": "conteo regresivo", "every": "second"}]}
```

widget.js:
```js
// Próxima función: a la izquierda la ruta de vuelo Santa Cruz → Tunja y la cuenta regresiva al 1 de febrero de 2027,
// a la derecha las fotos del repositorio, una nueva cada media hora, enteras en un marco de su propia forma. Paleta de "Cinco meses".
const M = Modifier, { Normal, Medium, SemiBold, Bold } = FontWeight, middle = Alignment.CenterVertically, center = Alignment.CenterHorizontally;
const K = { ink: "#F6ECDC", soft: "#D9C6AE", gold: "#D4AD62", paper: "#F3E7D2", rose: "#EF8FB0" };
const GROUND = Brush.verticalGradient(["#4A1424", "#1A060D"]), SERIF = FontFamily.Serif;
const fade = (c, a) => Color(c).copy({ alpha: a });
const BOG = "America/Bogota", META = Date.parse("2027-02-01T00:00:00-05:00"), SALIDA = Date.parse("2026-06-24T11:00:00-05:00"), HALF = 1800000;
const FOTOS = ["Tunja, Boyacá", "Tunja, Boyacá", "De viaje", "Puente de Boyacá", "De viaje", "Lago de Tota, Boyacá", "Tunja, Boyacá", "Iza, Boyacá", "Del Llano a la Sierra"];
const RATIO = [9 / 16, 16 / 9, 3 / 4, 9 / 16, 16 / 9, 3 / 4, 3 / 4, 3 / 4, 16 / 9];   // width / height of each photo, so none is cut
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
const DIA_META = dayAt(2027, 2, 1);

const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, fontFamily: SERIF, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });

const estado = now => {
  const slot = Math.floor(now / HALF) * HALF, ms = META - now, part = Math.min(1, Math.max(0, (slot - SALIDA) / (META - SALIDA)));   // the plane moves each half hour
  return { counting: ms > 0, days: Math.floor(ms / DAY), today: DIA_META === dayOf(now, BOG), done: part, pct: share(slot - SALIDA, META - SALIDA), foto: Math.floor(now / HALF) % FOTOS.length };
};

// The route: a dotted arc from Santa Cruz to Tunja, the part flown in gold, the plane where the wait stands now.
const big = (p, k) => p.replace(/-?\d*\.?\d+/g, n => (+n * k).toFixed(2));
const AVION = big("M0-8.5c.9 0 1.4.8 1.4 1.7v4.4l6.6 4v1.8L1.4.1v4.6l2 1.5v1.4L0 6.8l-3.4.8V6.2l2-1.5V.1L-8 1.9V.1l6.6-4v-4.4c0-.9.5-1.7 1.4-1.7z", 1.6);
const A = [16, 84], B = [150, -14], C = [284, 84];
const qAt = t => [0, 1].map(i => (1 - t) ** 2 * A[i] + 2 * (1 - t) * t * B[i] + t * t * C[i]);
const ruta = (s, m) => {
  const pts = Array.from({ length: 25 }, (_, i) => qAt(s.done * i / 24)), [px, py] = qAt(s.done);
  const dx = 2 * (1 - s.done) * (B[0] - A[0]) + 2 * s.done * (C[0] - B[0]), dy = 2 * (1 - s.done) * (B[1] - A[1]) + 2 * s.done * (C[1] - B[1]);
  return Canvas(m.semantics({ contentDescription: "Ruta de Santa Cruz a Tunja, " + s.pct + "% del camino" }), { viewport: [300, 100] }, d => {
    d.drawPath({ path: Path(`M${A} Q${B} ${C}`), color: fade(K.gold, 0.45), style: Stroke({ width: 1.5, cap: StrokeCap.Round, pathEffect: PathEffect.dashPathEffect([2, 7]) }) });
    if (s.done > 0) d.drawPath({ path: Path("M" + pts.map(([x, y]) => x.toFixed(1) + " " + y.toFixed(1)).join(" L")), color: K.gold, style: Stroke({ width: 2.5, cap: StrokeCap.Round }) });
    for (const [x, y] of [A, C]) { d.drawCircle({ color: K.gold, radius: 4.5, center: Offset(x, y) }); d.drawCircle({ color: fade(K.gold, 0.4), radius: 10, center: Offset(x, y), style: Stroke({ width: 1 }) }); }
    d.drawCircle({ color: fade(K.gold, 0.14), radius: 26, center: Offset(px, py) });
    d.drawCircle({ color: fade(K.gold, 0.22), radius: 19, center: Offset(px, py) });
    d.drawCircle({ color: "#1A060D", radius: 15, center: Offset(px, py) });
    d.drawCircle({ color: K.gold, radius: 15, center: Offset(px, py), style: Stroke({ width: 1.2 }) });
    d.translate(px, py, () => d.rotate({ degrees: Math.atan2(dy, dx) * 180 / Math.PI + 90, pivot: Offset(0, 0) }, () => d.drawPath({ path: Path(AVION), color: K.ink })));
  });
};
const places = (w, km) => Row(M.fillMaxWidth(), { verticalAlignment: middle },
  say("Santa Cruz", 13, Normal, K.soft), Spacer(M.weight(1)), km ? say("2.824 km", 13, Medium, K.gold) : null, km ? Spacer(M.weight(1)) : null, say("Tunja", 13, Normal, K.soft));

// The count: the days large, then hours, minutes and seconds that tick on the phone.
const dias = (s, most, long) => !s.counting
  ? say(s.today ? "¡Hoy!" : "Juntos", most, Bold, K.ink, M, { autoSize: TextAutoSize.StepBased({ minFontSize: 20, maxFontSize: most }) })
  : Row({ verticalAlignment: Alignment.Bottom, horizontalArrangement: Arrangement.spacedBy(6) },
    say(s.days, most, Bold, K.ink, M.weight(1, false), { fontFeatureSettings: "tnum", autoSize: TextAutoSize.StepBased({ minFontSize: 20, maxFontSize: most }) }),
    say(s.days === 1 ? "día" : long ? "días para verte" : "días", 15, Medium, K.gold, M.padding({ bottom: most / 8 })));
const reloj = (s, size, labels, tw) => !s.counting
  ? say(s.today ? "es el día" : "otra vez", size, Medium, K.gold)
  : Column({ verticalArrangement: Arrangement.spacedBy(2) },
    Chronometer({ base: META - s.days * DAY, countDown: true, color: K.ink, fontSize: size, fontWeight: SemiBold, fontFamily: SERIF }),
    labels ? say(tw >= 125 ? "horas · min · seg" : "h · min · s", 13, Normal, K.soft) : null);
const camino = s => Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(6) },
  LinearProgressIndicator(M.fillMaxWidth().height(4), { during: [SALIDA, META], color: K.gold, trackColor: fade(K.gold, 0.22) }),
  say(s.counting ? s.pct + "% del camino" : "Llegamos", 13, Normal, K.soft));

// The photo, whole: a cream frame in the photo's own shape, as large as the room lets it be, centered; its place under it where there is room.
const foto = (s, bw, bh) => {
  const r = RATIO[s.foto], name = FOTOS[s.foto], fitsName = name.length * 13 * 0.6 <= bw;
  const cap = fitsName && bh - 10 - (bw - 10) / r >= 28, room = bh - (cap ? 26 : 0);
  const iw = Math.floor(Math.min(bw - 10, (room - 10) * r)), ih = Math.floor(iw / r);
  return Column(M.size(bw, bh), { verticalArrangement: Arrangement.spacedBy(8, Alignment.CenterVertically), horizontalAlignment: center },
    Box(M.size(iw + 10, ih + 10).background(K.paper, RoundedCornerShape(12)).padding(5),
      Image(fotoUrl(s.foto), M.size(iw, ih).clip(RoundedCornerShape(8)), { contentScale: ContentScale.Crop, contentDescription: "Foto: " + name })),
    cap ? say(name, 13, Medium, K.soft, M, { textAlign: TextAlign.Center }) : null);
};

widget = {
  initialState: {}, refreshMinutes: 360,
  timeline(ctx) {   // each half hour: a new photo, the plane a little further; the days go down at midnight in Colombia, also on the half hour
    const at = Math.floor(ctx.now / HALF);
    return Array.from({ length: 26 }, (_, i) => ({ at: (at + i + 1) * HALF + 1000, state: {} }));
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, E = 16, s = estado(ctx.now), w = W - 2 * E, h = H - 2 * E;
    const root = content => Surface({ color: GROUND, contentColor: K.ink }, content);
    if (f === "wide" || f === "large") {   // the count on the left, the photo on the right: 40% for a portrait, half for a landscape
      const pw = Math.round((w - 14) * (RATIO[s.foto] > 1 ? 0.5 : 0.4)), tw = w - 14 - pw, large = f === "large", flat = h < 110, short = h < 150;
      const most = large ? 64 : flat ? 28 : short ? 40 : 48, clock = large ? 28 : flat ? 15 : short ? 17 : 20, labels = large || !short;
      const routeRoom = h - (large ? 20 + 16 + 17 + 64 * 1.2 + 34 + 36 + 6 * 8 : 16 + most * 1.2 + clock * 1.2 + (labels ? 18 : 0) + 4 * 6);
      const named = routeRoom >= (large ? 26 : 80);
      if (large && RATIO[s.foto] > 1 && h >= 380) {   // a landscape photo in a high cell: across the top, whole; the route and the count under it
        const fh = Math.min(Math.round(h * 0.42), Math.round((w - 10) / RATIO[s.foto] + 10));
        return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(8) },
          Row(M.fillMaxWidth(), { verticalAlignment: Alignment.Bottom },
            say("Próxima función", 17, SemiBold, K.gold, M.weight(1)), say(w >= 320 ? "1 de febrero de 2027" : "1 feb 2027", 13, Normal, K.soft)),
          foto(s, w, fh),
          ruta(s, M.weight(1).fillMaxWidth()),
          places(w, w >= 260),
          Row(M.fillMaxWidth(), { verticalAlignment: Alignment.Bottom, horizontalArrangement: Arrangement.spacedBy(12) },
            Box(M.weight(1), dias(s, 56, w >= 300)), reloj(s, 24, true, 140)),
          camino(s)));
      }
      return root(Row(M.fillMaxSize().padding(E), { horizontalArrangement: Arrangement.spacedBy(14) },
        Column(M.weight(1).fillMaxHeight(), { verticalArrangement: Arrangement.spacedBy(large ? 8 : 6) },
          flat ? null : say(tw >= 112 ? "Próxima función" : "1 de febrero", large && tw >= 150 ? 17 : 13, SemiBold, K.gold),
          large ? say(tw >= 165 ? "1 de febrero de 2027" : "1 de febrero", 13, Normal, K.soft) : null,
          !flat && routeRoom >= 24 ? ruta(s, M.weight(1).fillMaxWidth()) : Spacer(M.weight(1)),
          named && tw >= 120 ? places(tw, large && tw >= 200) : null,
          dias(s, most, large && tw >= 190),
          reloj(s, clock, labels, tw),
          large ? camino(s) : null),
        foto(s, pw, h)));
    }
    // Small and tall: the photo above (40%), the route and the count below.
    const tall = f === "tall", ph = Math.round(h * 0.4), most = tall ? 48 : 34;
    const rest = h - ph - (tall ? 10 : 6) * 3 - most * 1.2 - (tall ? 24 + 16 + 34 + 16 : 18);
    return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(tall ? 10 : 6) },
      foto(s, w, ph),
      rest >= 24 ? ruta(s, M.weight(1).fillMaxWidth()) : Spacer(M.weight(1)),
      tall && rest >= 24 && w >= 120 ? places(w, false) : null,
      dias(s, most, false),
      reloj(s, tall ? 20 : 15, tall && h >= 300, w),
      tall && h >= 300 ? camino(s) : null));
  },
};
```
