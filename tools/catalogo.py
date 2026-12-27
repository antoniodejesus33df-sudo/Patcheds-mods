import json, io, os, urllib.request, urllib.parse
from PIL import Image
API = 'https://api.modrinth.com/v2'
RAW = 'https://raw.githubusercontent.com/antoniodejesus33df-sudo/Patcheds-mods/main/'
MCS = ['1.21.1', '1.21.4', '1.21.11']
MODS = """sodium|Más FPS al dibujar el mundo. No lo uses junto con VulkanMod.
lithium|Optimiza la lógica del juego.
ferrite-core|Usa menos memoria RAM.
entityculling|No dibuja las entidades que no ves.
immediatelyfast|Interfaz y textos más rápidos.
moreculling|Oculta caras que no se ven para ganar FPS.
dynamic-fps|Baja los FPS cuando no estás jugando y ahorra batería.
krypton|Mejora la conexión en servidores.
c2me-fabric|Carga chunks usando más núcleos.
cull-leaves|Hojas más ligeras.
ebe|Cofres y carteles más rápidos.
debugify|Corrige errores del juego original.
modmenu|Lista y ajustes de tus mods.
zoomify|Zoom con una tecla.
appleskin|Muestra cuánto alimenta la comida.
jade|Dice qué bloque o criatura estás mirando.
xaeros-minimap|Minimapa en pantalla.
xaeros-world-map|Mapa completo del mundo.
journeymap|Mapa con puntos guardados.
shulkerboxtooltip|Ve el contenido de las cajas shulker.
mouse-tweaks|Mueve objetos del inventario más fácil.
betterf3|Pantalla F3 más clara.
chat-heads|Cabezas de jugadores en el chat.
3dskinlayers|Capas de la skin en 3D.
not-enough-animations|Animaciones estilo 1.7.
wavey-capes|Capas que se mueven.
eating-animation|Animación al comer.
visuality|Partículas nuevas.
presence-footsteps|Sonidos de pasos variados.
sound-physics-remastered|Eco y sonido realista.
lambdynamiclights|Las antorchas en la mano alumbran.
continuity|Texturas conectadas.
capes|Muestra capas de otros servicios.
status-effect-bars|Barra del tiempo de los efectos.
litematica|Esquemas para construir.
freecam|Cámara libre.
no-chat-reports|Evita los reportes de chat.
iris|Shaders. No funciona con VulkanMod.
gamma-utils|Ver en la oscuridad.
natural-motion-blur|Desenfoque de movimiento."""

def get(url):
    r = urllib.request.Request(url, headers={'User-Agent': 'antoniodejesus33df-sudo/Patcheds-mods'})
    with urllib.request.urlopen(r, timeout=30) as x: return x.read()
def api(path): return json.loads(get(API + path))

def icon(slug, url):
    os.makedirs('icons', exist_ok=True)
    Image.open(io.BytesIO(get(url))).convert('RGBA').resize((128, 128)).save(f'icons/{slug}.png')
    return RAW + f'icons/{slug}.png'

catalog = json.load(open('catalog.json'))
mods = [m for m in catalog['mods'] if not m.get('modrinth')]
for m in mods:
    if m['id'] == 'vulkanmod':
        m['icon'] = icon('vulkanmod', api('/project/vulkanmod')['icon_url'])
for line in MODS.split('\n'):
    slug, text = line.split('|')
    try:
        p = api('/project/' + slug)
        ok = []
        for mc in MCS:
            q = urllib.parse.urlencode({'loaders': '["fabric"]', 'game_versions': json.dumps([mc])})
            if api(f'/project/{slug}/version?{q}'): ok.append(mc)
        if not ok: raise Exception('sin versión para ' + ', '.join(MCS))
        mods.append({'id': slug, 'name': p['title'], 'version': '', 'description': text, 'modrinth': slug,
                     'loader': 'Fabric', 'minecraft': ok, 'vulkan11': False, 'icon': icon(slug, p['icon_url'])})
        print('OK', slug, ok)
    except Exception as e:
        print(f'::warning::{slug}: {e}')
print(f"::notice::total modrinth {sum(1 for m in mods if m.get('modrinth'))}")
json.dump({'mods': mods}, open('catalog.json', 'w'), indent=2, ensure_ascii=False)
