shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never, blend_add;

// AnimForge parçacık tanesi: 0 kıvılcım, 1 toz, 2 yumuşak, 3 kabarcık, 4 duman. Renk ve saydamlık parçacıktan (COLOR).
uniform float sprite = 2.0;
// V2b.2: yüzü (0 kameraya, 1 hızına: Y hızın yönünde, 2 yere yatık, 3 dik), açısıyla dönmesi, resmi ve sayfası
uniform float face = 0.0;
uniform float turn = 0.0;
uniform float use_tex = 0.0;
uniform sampler2D tex : source_color, filter_linear, repeat_disable;
uniform vec2 grid = vec2(1.0, 1.0);
// C3: genişliği yüksekliğine bölü (resmin hücre şekliyle çarpılır: 1:2 bir hücre kendiliğinden 1:2 çizilir)
uniform float aspect = 1.0;
// V2b.6: bir yüzeye değdiği yerde kaç metrede eriyerek karışır (0: hiç)
uniform float soft = 0.0;
uniform sampler2D depth_tex : hint_depth_texture, filter_linear;
// yoğunluğa göre renk (C11): katmanın yoğunluğu (0 ince – 1 dolu) bu degradeden okunur; use_ramp 0: kendi renkleri
uniform float use_ramp = 0.0;
uniform sampler2D density_ramp : source_color, filter_linear, repeat_disable;
vec3 ramp_at(float g) { return texture(density_ramp, vec2(clamp(g, 0.0, 1.0), 0.5)).rgb; }

float h(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float vn(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	vec2 u = f * f * (3.0 - 2.0 * f);
	return mix(mix(h(i), h(i + vec2(1.0, 0.0)), u.x), mix(h(i + vec2(0.0, 1.0)), h(i + vec2(1.0, 1.0)), u.x), u.y);
}

// a steady number per particle (INSTANCE_CUSTOM is read in vertex() only); its angle and its sheet's place
varying float v_seed;
varying float v_angle;
varying float v_frame;

void vertex() {
	v_seed = fract(INSTANCE_CUSTOM.x * 13.37);
	v_angle = INSTANCE_CUSTOM.x;
	v_frame = INSTANCE_CUSTOM.z;
	// its width: its picture's cell shape times its aspect (the app's particleAspect), before any turn
	vec2 ts = vec2(textureSize(tex, 0));
	float cell = use_tex > 0.5 && ts.y > 0.0 ? (ts.x / max(grid.x, 1.0)) / (ts.y / max(grid.y, 1.0)) : 1.0;
	VERTEX.x *= aspect * cell;
	vec3 sc = vec3(length(MODEL_MATRIX[0].xyz), length(MODEL_MATRIX[1].xyz), length(MODEL_MATRIX[2].xyz));
	if (face < 0.5) {
		// face the camera, keep the particle's own size
		mat4 m = mat4(normalize(INV_VIEW_MATRIX[0]), normalize(INV_VIEW_MATRIX[1]), normalize(INV_VIEW_MATRIX[2]), MODEL_MATRIX[3]);
		m = m * mat4(vec4(sc.x, 0.0, 0.0, 0.0), vec4(0.0, sc.y, 0.0, 0.0), vec4(0.0, 0.0, sc.z, 0.0), vec4(0.0, 0.0, 0.0, 1.0));
		MODELVIEW_MATRIX = VIEW_MATRIX * m;
	} else {
		vec3 to_cam = INV_VIEW_MATRIX[3].xyz - MODEL_MATRIX[3].xyz;
		vec3 x; vec3 y; vec3 z;
		if (face < 1.5) {
			// along its velocity (the process material turns Y to it), turned about it to the camera
			y = normalize(MODEL_MATRIX[1].xyz); x = normalize(cross(y, normalize(to_cam))); z = cross(x, y);
		} else if (face < 2.5) {
			// lying flat
			x = vec3(1.0, 0.0, 0.0); y = vec3(0.0, 0.0, -1.0); z = vec3(0.0, 1.0, 0.0);
		} else {
			// standing up, turned about up only
			y = vec3(0.0, 1.0, 0.0); vec3 t = vec3(to_cam.x, 0.0, to_cam.z); z = length(t) > 1e-5 ? normalize(t) : vec3(0.0, 0.0, 1.0); x = cross(y, z);
		}
		MODELVIEW_MATRIX = VIEW_MATRIX * mat4(vec4(x * sc.x, 0.0), vec4(y * sc.y, 0.0), vec4(z * sc.z, 0.0), MODEL_MATRIX[3]);
	}
}

// bu kullanımın rengi ve parlaklığı (af_effect.gd set_look; animasyon dokunmaz)
uniform vec3 use_tint : source_color = vec3(1.0);
uniform float use_gain = 1.0;

void fragment() {
	vec2 q = UV * 2.0 - 1.0;
	// its own turn (a streak keeps its line)
	if (turn > 0.5 && face != 1.0) { float c = cos(v_angle), s = sin(v_angle); q = mat2(vec2(c, -s), vec2(s, c)) * q; }
	float d = length(q);
	float seed = v_seed;
	float a;
	vec3 col = COLOR.rgb;
	if (use_tex > 0.5) {
		// a picture, or a frame of a sheet (left to right, top to bottom; the frame from the process material's animation)
		vec2 uv = q * 0.5 + 0.5;
		float n = grid.x * grid.y;
		float fr = min(n - 1.0, floor(fract(v_frame) * n));
		vec2 cell = vec2(mod(fr, grid.x), floor(fr / grid.x));
		vec4 t = texture(tex, (cell + uv) / grid);
		a = t.a;
		col = use_ramp > 0.5 ? col * ramp_at(t.a * max(t.r, max(t.g, t.b))) : col * t.rgb;
		if (abs(q.x) > 1.0 || abs(q.y) > 1.0) a = 0.0;
		ALBEDO = col * use_tint * use_gain;
		ALPHA = clamp(a * COLOR.a, 0.0, 1.0);
	} else {
	// g: the sprite's own density here, for the ramp (as the app's)
	float g;
	if (sprite < 0.5) { a = pow(max(0.0, 1.0 - d), 3.0); g = a; if (use_ramp < 0.5) col += vec3(1.0) * pow(max(0.0, 1.0 - d), 8.0); }
	else if (sprite < 1.5) { a = smoothstep(1.0, 0.2, d) * (0.45 + 0.55 * vn(q * 3.0 + seed * 17.0)); g = a; }
	else if (sprite < 2.5) { a = exp(-d * d * 3.5); g = a; }
	else if (sprite < 3.5) {
		float ring = smoothstep(0.78, 0.9, d) * smoothstep(1.0, 0.92, d);
		float hi = smoothstep(0.35, 0.0, length(q - vec2(-0.35, 0.35)));
		a = ring + hi * 0.9 + 0.08; g = a;
		if (use_ramp < 0.5) col = mix(col, vec3(1.0), hi * 0.7);
	} else {
		float c = cos(seed * 6.28), s = sin(seed * 6.28);
		vec2 r = mat2(vec2(c, s), vec2(-s, c)) * q;
		float n = vn(r * 2.2 + seed * 9.0) * 0.6 + vn(r * 4.7 - seed * 5.0) * 0.4;
		a = smoothstep(1.0, 0.1, d) * smoothstep(0.25, 0.75, n + 0.35 * (1.0 - d)) * 0.35; g = a / 0.35;
	}
	if (use_ramp > 0.5) col = COLOR.rgb * ramp_at(g);
	if (d > 1.0) a = 0.0;
	ALBEDO = col * use_tint * use_gain;
	ALPHA = clamp(a * COLOR.a, 0.0, 1.0);
	}
	if (soft > 0.0) {
		float depth = texture(depth_tex, SCREEN_UV).r;
		vec4 v = INV_PROJECTION_MATRIX * vec4(SCREEN_UV * 2.0 - 1.0, depth, 1.0);
		float scene_z = -v.z / v.w;
		ALPHA *= clamp((scene_z + VERTEX.z) / soft, 0.0, 1.0);
	}
}
