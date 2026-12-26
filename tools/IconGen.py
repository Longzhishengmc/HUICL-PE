from PIL import Image, ImageDraw, ImageFont

S = 432
img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
grad = Image.new('RGB', (S, S))
gp = grad.load()
for y in range(S):
    t = y / (S - 1)
    r = int(26 + (10 - 26) * t)
    g = int(126 + (70 - 126) * t)
    b = int(70 + (38 - 70) * t)
    for x in range(S):
        gp[x, y] = (r, g, b)
mask = Image.new('L', (S, S), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, S - 1, S - 1], radius=96, fill=255)
img.paste(grad, (0, 0), mask)

d = ImageDraw.Draw(img)
face = [
    [0, 0, 0, 0, 0, 0, 0, 0],
    [0, 0, 0, 0, 0, 0, 0, 0],
    [0, 1, 1, 0, 0, 1, 1, 0],
    [0, 1, 1, 0, 0, 1, 1, 0],
    [0, 0, 0, 1, 1, 0, 0, 0],
    [0, 0, 1, 1, 1, 1, 0, 0],
    [0, 0, 1, 1, 1, 1, 0, 0],
    [0, 0, 0, 1, 1, 0, 0, 0],
]
cell = 36
ox = (S - cell * 8) // 2
oy = (S - cell * 8) // 2 - 14
for r in range(8):
    for c in range(8):
        if face[r][c]:
            d.rectangle([ox + c * cell, oy + r * cell, ox + c * cell + cell - 1, oy + r * cell + cell - 1],
                        fill=(12, 34, 18, 255))

try:
    f = ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 96)
except Exception:
    f = ImageFont.load_default()
tw = d.textlength("PE", font=f)
d.text((S - tw - 34, S - 132), "PE", font=f, fill=(255, 255, 255, 235))

out = "src/main/res/mipmap/ic_launcher.png"
img.save(out)
print("saved", out)
