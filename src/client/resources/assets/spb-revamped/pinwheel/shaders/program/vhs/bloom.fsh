uniform sampler2D DiffuseSampler0;
uniform sampler2D HighlightsSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
	vec4 color = texture(DiffuseSampler0, texCoord);

	float chromAbb = 0.003 * abs(texCoord.x - 0.5);
	color.r = texture(DiffuseSampler0, texCoord + chromAbb).r;
	color.g = texture(DiffuseSampler0, texCoord - chromAbb).g;

	vec4 highlights = vec4(0.0);
	// 五级高光按 1/2 到 1/32 的尺寸打包在同一张图中。重建光晕时必须线性插值，
	// 否则最后一级的单个纹素会铺满 32×32 像素，镜头畸变又会进一步放大方格。
	// Veil 1.21.1 在 highlight_blur.json 中用 filter.blur 开启插值，仅作用于高光图。
	float scale = 2.0;
	float offset = 0;
	for(int i = 0; i < 5; i++) {
		vec2 uv = (vec2(texCoord.x + offset * scale, texCoord.y)) / scale;
		// 旧式 i / 5 为整数除法，五次都得到 0。显式等权叠加以保留原有亮度，
		// 避免依赖 smoothstep 上下界倒置时各显卡未定义的结果。
		highlights += texture(HighlightsSampler, uv);
		offset = (1.0 - (1.0/ scale));
		scale *= 2.0;
	}
	fragColor = color + highlights;
}
