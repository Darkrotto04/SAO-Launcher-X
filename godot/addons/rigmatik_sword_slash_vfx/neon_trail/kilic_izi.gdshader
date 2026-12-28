shader_type spatial;
render_mode unshaded, blend_mix, cull_disabled, depth_draw_never;

// AnimForge kılıç izi. head / tail: izin görünen kısmı (0-1), animasyonla sürülür.
// layer: 0 en üst katman (kenar parlaması ondadır), 1 ve 2 alttaki katmanlar.
uniform float head = 0.0;
uniform float tail = 0.0;
uniform float layer = 0.0;
uniform float noise_scale = 1.0;
uniform float flow = 1.5;
uniform float erosion = 0.45;
uniform float intensity = 2.6;
uniform float streak = 0.7;
uniform float rim_glow = 0.8;
// doku: parlaklık = boya miktarı. use_tex = 1 iken hesaplanan gürültünün yerine geçer.
uniform sampler2D tex : repeat_enable, filter_linear;
uniform float use_tex = 0.0;
uniform float tex_scale = 1.0;
uniform vec3 color : source_color = vec3(0.49, 0.23, 0.93);
uniform vec3 mid_color : source_color = vec3(0.15, 0.39, 0.92);
uniform vec3 tip_color : source_color = vec3(0.96, 0.82, 1.0);
// the swing over, the trail breaks up (0 → 1); nothing is drawn under the ground (world height)
uniform float fade = 0.0;
uniform float ground_y = 0.0;
// V2b.3 (hepsi kapalı: bugünkü iz): doku metreyle döşenir; yaşa göre renk, opaklık, genişlik (8 eşit örnek); biterken
// 0 gürültü yer, 1 solar, 2 kuyruk başa yetişir. Örnekler uv2'den (metre) ve aynı formülden.
uniform float tile_mode = 0.0;
uniform float uv_tile = 1.0;
uniform float width_on = 0.0;
uniform float alpha_on = 0.0;
uniform float ramp_on = 0.0;
uniform float end_mode = 0.0;
uniform vec3 life_color[8];
uniform float life_alpha[8];
uniform float life_width[8];

float hash(vec2 p) {
  uvec2 q = uvec2(ivec2(p)) * uvec2(1597334673u, 3812015801u);
  uint n = (q.x ^ q.y) * 1597334673u;
  return float(n) * (1.0 / 4294967295.0);
}
float vnoise(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	vec2 u = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm(vec2 p) { return 0.55 * vnoise(p) + 0.3 * vnoise(p * 2.1 + 3.7) + 0.15 * vnoise(p * 4.3 + 9.1); }
vec3 lifeRamp(float u) { float k = clamp(u, 0.0, 1.0) * 7.0; int i = int(min(floor(k), 6.0)); return mix(life_color[i], life_color[i + 1], k - float(i)); }
float lifeAlpha(float u) { float k = clamp(u, 0.0, 1.0) * 7.0; int i = int(min(floor(k), 6.0)); return mix(life_alpha[i], life_alpha[i + 1], k - float(i)); }
float lifeWidth(float u) { float k = clamp(u, 0.0, 1.0) * 7.0; int i = int(min(floor(k), 6.0)); return mix(life_width[i], life_width[i + 1], k - float(i)); }

void fragment() {
	float wy = (INV_VIEW_MATRIX * vec4(VERTEX, 1.0)).y;
	
	float x = UV.x, y = UV.y;
	float t = clamp((x - tail) / max(1e-4, head - tail), 0.0, 1.0);     // 0 at the tail, 1 at the blade
	// (V2b.3: the pattern's place along it: the stroke's 0-1, or metres over the tile, so it never swims)
	float xs = tile_mode > 0.5 ? UV2.x / max(1e-3, uv_tile) : x;
	// flow lines: long along the swing, fine across it, bent by a slower noise
	// (the strokes drift across the ribbon as they go and are bent sideways, so they never read as even rings)
	vec2 p = vec2(xs * noise_scale * 5.5 - TIME * flow * 0.35 + layer * 7.3, y * noise_scale * (2.4 + 6.5 * streak) + xs * 2.2 + layer * 3.1);
	float bend = fbm(p * 0.5 + 11.0);
	float n = fbm(p + vec2(bend * 1.3, bend * 2.8));
	// strokes from a picture, when one is given: its width runs along the swing and streams, its height lies across the blade
	if (use_tex > 0.5) n = mix(n, texture(tex, vec2(xs * tex_scale * 2.0 - TIME * flow * 0.12 + layer * 0.37, y)).r, 0.85);
	float lines = mix(n, smoothstep(0.32, 0.72, n), streak);
	// across the blade: each layer starts further out; the outer edge stays crisp
	float lo = layer * 0.2;
	float across = smoothstep(lo, lo + 0.3, y) * smoothstep(1.0, 0.975, y);
	// the tail thins toward the outer edge, like the end of a brush stroke
	float yl = 1.0 - (0.2 + 0.8 * pow(t, 0.75));
	float taper = smoothstep(yl, yl + 0.16, y);
	// and the noise eats it away, tail first
	float eat = erosion * (1.0 - t) * 1.3 + layer * 0.06;
	float cut = smoothstep(eat, eat + 0.1, lines + t * 0.22);
	float inside = step(tail, x) * step(x, head);
	float a = across * taper * cut * inside;
	// V2b.3, over its age (0 at the point that follows, 1 at the tail): its width from the outer edge in, its opacity
	if (width_on > 0.5) { float wv = lifeWidth(1.0 - t); a *= smoothstep(1.0 - wv - 0.03, 1.0 - wv + 0.03, y); }
	if (alpha_on > 0.5) a *= lifeAlpha(1.0 - t);
	// colour: body → middle → edge, pushed by the flow lines; deeper layers stay darker
	float g = clamp(t * 0.55 + y * 0.45 + (lines - 0.5) * 0.6 - layer * 0.22, 0.0, 1.0);
	vec3 col = g < 0.5 ? mix(color, mid_color, g * 2.0) : mix(mid_color, tip_color, (g - 0.5) * 2.0);
	col *= (0.7 + 0.6 * lines) * intensity;
	// V2b.3: its colour over its age in place of body → middle → edge
	if (ramp_on > 0.5) col = lifeRamp(1.0 - t) * (0.7 + 0.6 * lines) * intensity;
	col += tip_color * smoothstep(0.66, 0.78, n) * streak * intensity * 0.7;   // glossy highlights on the strokes
	// bright rim on the outer edge (top layer only)
	float rim = smoothstep(0.955, 0.99, y) * rim_glow * (0.35 + 0.65 * t) * inside * step(layer, 0.5) * smoothstep(eat * 0.5, eat * 0.5 + 0.1, lines + t * 0.4);
	col += vec3(1.0) * rim * intensity * 1.4;
	a = clamp(a + rim, 0.0, 1.0);
	// the swing over, it breaks up: the noise eats it away (the faint strokes first), the edges of the holes glowing
	float gone = fade * 1.15;
	float burn = 1.0 - smoothstep(lines - 0.1, lines + 0.02, gone);
	// (V2b.3: or it fades out, or its tail catches up with its head, which the window does: no burning edges then)
	col += tip_color * intensity * 0.8 * step(0.001, fade) * (1.0 - smoothstep(0.0, 0.09, abs(lines - gone))) * (1.0 - step(0.5, end_mode));
	a *= end_mode > 1.5 ? 1.0 : end_mode > 0.5 ? 1.0 - fade : burn;
	// nothing under the ground: a blade driven into it leaves its trail at the ground (it goes in over a few cm)
	a *= smoothstep(ground_y, ground_y + 0.04, wy);
	
	ALBEDO = col;
	ALPHA = a;
}
