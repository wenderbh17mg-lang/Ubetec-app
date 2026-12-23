#!/usr/bin/env python3
"""Modelos 3D da navegação do app (v1.12): símbolo da UBETEC, seta, carro, furgão, moto e o pino do destino.

Desenhos próprios, gerados por código (nenhum arquivo de terceiros).
Uso:  python3 ferramentas/modelos3d.py      (precisa de numpy)
Saída: android/app/src/main/assets/navegacao/<icone>_<cor>.glb e destino.glb

Eixos do glTF: Y para cima. A FRENTE aponta para -Z, que no mapa da Mapbox é o norte com rotação 0.
Unidade: metro. O tamanho na tela é acertado no app (NavegacaoActivity.escalaDoModelo).
"""
import json, math, os, struct, zlib
import numpy as np

CORES = {'azul': '#1D4ED8', 'verde': '#0F7A55', 'laranja': '#EA580C', 'vermelho': '#B91C1C', 'preto': '#111827'}
SAIDA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'android', 'app', 'src', 'main', 'assets', 'navegacao')


def rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def clarear(h, f):
    return tuple(c + (1 - c) * f for c in rgb(h))


def escurecer(h, f):
    return tuple(c * (1 - f) for c in rgb(h))


def linear(c):
    return [((x + .055) / 1.055) ** 2.4 if x > .04045 else x / 12.92 for x in c]


def png(largura, altura, pixel):
    """PNG RGB simples (para o degradê do símbolo)"""
    linhas = b''.join(b'\0' + b''.join(bytes(max(0, min(255, round(v * 255))) for v in pixel(x, y)) for x in range(largura)) for y in range(altura))
    parte = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    return b'\x89PNG\r\n\x1a\n' + parte(b'IHDR', struct.pack('>IIBBBBB', largura, altura, 8, 2, 0, 0, 0)) + parte(b'IDAT', zlib.compress(linhas, 9)) + parte(b'IEND', b'')


class Modelo:
    def __init__(self):
        self.materiais, self.tris = {}, {}

    def material(self, nome, cor, aspereza=.6, metal=0., brilho=None, textura=None):
        self.materiais[nome] = dict(cor=cor, aspereza=aspereza, metal=metal, brilho=brilho, textura=textura)
        self.tris[nome] = []

    def tri(self, m, a, b, c, uv=None):
        a, b, c = (np.asarray(p, float) for p in (a, b, c))
        if np.linalg.norm(np.cross(b - a, c - a)) > 1e-9:
            self.tris[m].append((a, b, c, uv))

    def quad(self, m, a, b, c, d):
        self.tri(m, a, b, c); self.tri(m, a, c, d)

    def solido(self, m, faces, centro):
        """faces planas de um sólido convexo (listas de pontos): vira cada uma para fora"""
        centro = np.asarray(centro, float)
        for f in faces:
            p = [np.asarray(x, float) for x in f]
            n = np.cross(p[1] - p[0], p[2] - p[0])
            if np.dot(n, sum(p) / len(p) - centro) < 0:
                p.reverse()
            for i in range(1, len(p) - 1):
                self.tri(m, p[0], p[i], p[i + 1])

    # ---------- formas ----------
    def caixa(self, m, x0, x1, y0, y1, z0, z1, T=None):
        T = T or (lambda p: p)
        v = [T(np.array([x, y, z], float)) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
        self.solido(m, [[v[0], v[1], v[3], v[2]], [v[4], v[5], v[7], v[6]], [v[0], v[1], v[5], v[4]], [v[2], v[3], v[7], v[6]], [v[0], v[2], v[6], v[4]], [v[1], v[3], v[7], v[5]]], sum(v) / 8)

    def cilindro_x(self, m, cx, cy, cz, raio, largura, n=18, chanfro=0.):
        """cilindro com o eixo na horizontal (roda)"""
        ang = [2 * math.pi * i / n for i in range(n)]
        anel = lambda x, r: [np.array([x, cy + r * math.sin(a), cz + r * math.cos(a)]) for a in ang]
        l = largura / 2
        aneis = [anel(cx - l, raio - chanfro), anel(cx - l + chanfro, raio), anel(cx + l - chanfro, raio), anel(cx + l, raio - chanfro)] if chanfro else [anel(cx - l, raio), anel(cx + l, raio)]
        faces = [[a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]] for a, b in zip(aneis, aneis[1:]) for i in range(n)]
        self.solido(m, faces + [aneis[0], aneis[-1]], (cx, cy, cz))

    def esfera(self, m, c, r, n=14, k=9, esc=(1, 1, 1)):
        c = np.asarray(c, float)
        p = lambda i, j: c + r * np.array(esc) * np.array([math.sin(math.pi * j / k) * math.cos(2 * math.pi * i / n), math.cos(math.pi * j / k), math.sin(math.pi * j / k) * math.sin(2 * math.pi * i / n)])
        faces = []
        for i in range(n):
            for j in range(k):
                q = [p(i, j), p(i + 1, j), p(i + 1, j + 1), p(i, j + 1)]
                faces.append(q[1:] if j == 0 else q[:3] if j == k - 1 else q)
        self.solido(m, faces, c)

    def barra(self, m, a, b, la, lb, ea, eb):
        """barra de a até b (braços, pernas, tronco): meia largura em X e meia espessura em cada ponta"""
        a, b = np.asarray(a, float), np.asarray(b, float)
        d = (b - a) / np.linalg.norm(b - a)
        x = np.array([1., 0, 0]); x = x - d * np.dot(x, d); x /= np.linalg.norm(x)
        y = np.cross(d, x)
        A = [a + sx * la * x + sy * ea * y for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        B = [b + sx * lb * x + sy * eb * y for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        self.solido(m, [A, B] + [[A[i], A[(i + 1) % 4], B[(i + 1) % 4], B[i]] for i in range(4)], (a + b) / 2)

    def placa(self, m, contorno, h0, h1, T, contorno_topo=None, chanfro=0., topo=None, uv=None, lados=None):
        """chapa: contorno (u, v) no sentido anti-horário visto de cima, da altura h0 até h1, levada ao lugar por T(u, v, h)"""
        lados = lados or m
        n, ct = len(contorno), contorno_topo or contorno
        h = h1 - chanfro
        for i in range(n):
            a, b = contorno[i], contorno[(i + 1) % n]
            self.quad(lados, T(*a, h0), T(*b, h0), T(*b, h), T(*a, h))
            if chanfro:
                c, d = ct[i], ct[(i + 1) % n]
                self.quad(lados, T(*a, h), T(*b, h), T(*d, h1), T(*c, h1))
        tris = topo or [(ct[0], ct[i], ct[i + 1]) for i in range(1, n - 1)]
        for a, b, c in tris:
            self.tri(m, T(*a, h1), T(*b, h1), T(*c, h1), [uv(*p) for p in (a, b, c)] if uv else None)

    # ---------- GLB ----------
    def salvar(self, caminho, vinco=38):
        cos_v, chave = math.cos(math.radians(vinco)), lambda p: tuple(np.round(p, 4))
        buf, vistas, acess, mats, prims, texturas, imagens = bytearray(), [], [], [], [], [], []

        def guardar(dados, alvo=None):
            while len(buf) % 4: buf.append(0)
            v = dict(buffer=0, byteOffset=len(buf), byteLength=len(dados))
            if alvo: v['target'] = alvo
            buf.extend(dados); vistas.append(v)
            return len(vistas) - 1

        for nome, d in self.materiais.items():
            tris = self.tris[nome]
            if not tris: continue
            normais = []
            por_ponto = {}
            for i, (a, b, c, _) in enumerate(tris):
                n = np.cross(b - a, c - a); normais.append(n)
                for p in (a, b, c): por_ponto.setdefault(chave(p), []).append(i)
            unit = [n / np.linalg.norm(n) for n in normais]
            verts, mapa, idx = [], {}, []
            for i, (a, b, c, uv) in enumerate(tris):
                for k, p in enumerate((a, b, c)):
                    s = sum((normais[j] for j in por_ponto[chave(p)] if np.dot(unit[i], unit[j]) > cos_v), np.zeros(3))
                    s = s / np.linalg.norm(s)
                    reg = tuple(np.round(p, 4)) + tuple(np.round(s, 3)) + (tuple(np.round(uv[k], 4)) if uv else (0., 0.))
                    if reg not in mapa: mapa[reg] = len(verts); verts.append(reg)
                    idx.append(mapa[reg])
            v = np.array(verts, '<f4')
            pos, nor = v[:, :3], v[:, 3:6]
            nor = nor / np.linalg.norm(nor, axis=1, keepdims=True)
            attrs = {}
            acess.append(dict(bufferView=guardar(pos.astype('<f4').tobytes(), 34962), componentType=5126, count=len(v), type='VEC3', min=[float(x) for x in pos.min(0)], max=[float(x) for x in pos.max(0)])); attrs['POSITION'] = len(acess) - 1
            acess.append(dict(bufferView=guardar(nor.astype('<f4').tobytes(), 34962), componentType=5126, count=len(v), type='VEC3')); attrs['NORMAL'] = len(acess) - 1
            pbr = dict(baseColorFactor=[round(x, 5) for x in linear(d['cor'])] + [1], metallicFactor=d['metal'], roughnessFactor=d['aspereza'])
            if d['textura']:
                acess.append(dict(bufferView=guardar(v[:, 6:8].astype('<f4').tobytes(), 34962), componentType=5126, count=len(v), type='VEC2')); attrs['TEXCOORD_0'] = len(acess) - 1
                imagens.append(dict(bufferView=guardar(d['textura']), mimeType='image/png')); texturas.append(dict(source=len(imagens) - 1, sampler=0))
                pbr['baseColorTexture'] = dict(index=len(texturas) - 1)
            acess.append(dict(bufferView=guardar(np.array(idx, '<u2').tobytes(), 34963), componentType=5123, count=len(idx), type='SCALAR'))
            mat = dict(name=nome, pbrMetallicRoughness=pbr)
            if d['brilho']: mat['emissiveFactor'] = [round(x, 4) for x in linear(d['brilho'])]
            mats.append(mat)
            prims.append(dict(attributes=attrs, indices=len(acess) - 1, material=len(mats) - 1))
        while len(buf) % 4: buf.append(0)
        g = dict(asset=dict(version='2.0', generator='UBETEC modelos3d.py'), scene=0, scenes=[dict(nodes=[0])], nodes=[dict(mesh=0, name='veiculo')], meshes=[dict(primitives=prims)], materials=mats, accessors=acess, bufferViews=vistas, buffers=[dict(byteLength=len(buf))])
        if texturas: g.update(textures=texturas, images=imagens, samplers=[dict(magFilter=9729, minFilter=9729, wrapS=33071, wrapT=33071)])
        j = json.dumps(g, separators=(',', ':')).encode()
        j += b' ' * (-len(j) % 4)
        with open(caminho, 'wb') as f:
            f.write(struct.pack('<4sII', b'glTF', 2, 12 + 8 + len(j) + 8 + len(buf)) + struct.pack('<I4s', len(j), b'JSON') + j + struct.pack('<I4s', len(buf), b'BIN\0') + buf)
        return sum(len(t) for t in self.tris.values())


# ---------- contornos (u para a direita, v para a frente), sempre no sentido anti-horário ----------
def quadrado(l, r, n=7, cu=0., cv=0., a=None):
    a = a or l
    pts = []
    for cx, cy, a0 in ((l / 2 - r, a / 2 - r, 0), (-l / 2 + r, a / 2 - r, 90), (-l / 2 + r, -a / 2 + r, 180), (l / 2 - r, -a / 2 + r, 270)):
        pts += [(cu + cx + r * math.cos(math.radians(a0 + 90 * i / n)), cv + cy + r * math.sin(math.radians(a0 + 90 * i / n))) for i in range(n + 1)]
    return pts


def disco(r, n=20, cu=0., cv=0.):
    return [(cu + r * math.cos(2 * math.pi * i / n), cv + r * math.sin(2 * math.pi * i / n)) for i in range(n)]


def pino(raio, cy, bico, n=28):
    """contorno do pino de mapa: bico embaixo e cabeça redonda, com as retas encostando de leve na cabeça"""
    a = math.asin(raio / (cy - bico))
    return [(0, bico)] + [(raio * math.cos(-a + (math.pi + 2 * a) * i / n), cy + raio * math.sin(-a + (math.pi + 2 * a) * i / n)) for i in range(n + 1)]


def letra_u(lado, meia, n=12, pontas=6, cu=0., cv=0.):
    """o U da marca, nas proporções do ícone do app (abertura_icone.xml): devolve contorno e triângulos do topo"""
    x, topo, base = .1875 * lado, .21875 * lado, -.03125 * lado
    eixo = [(-x, topo), (-x, base)] + [(x * math.cos(math.pi + math.pi * i / n), base + x * math.sin(math.pi + math.pi * i / n)) for i in range(1, n)] + [(x, base), (x, topo)]
    fora, dentro = [], []
    for i, (px, py) in enumerate(eixo):
        ax, ay = eixo[max(0, i - 1)]; bx, by = eixo[min(len(eixo) - 1, i + 1)]
        if i == 1: ax, ay = px, py + 1        # começo e fim da curva: a direção é a do trecho reto
        if i == len(eixo) - 2: bx, by = px, py + 1
        dx, dy = bx - ax, by - ay
        if i in (1, len(eixo) - 2): dx, dy = (0, -1) if i == 1 else (0, 1)
        t = math.hypot(dx, dy); nx, ny = dy / t, -dx / t      # normal à direita do caminho = lado de dentro do U na descida
        dentro.append((px - nx * meia, py - ny * meia)); fora.append((px + nx * meia, py + ny * meia))
    # caminho desce pela esquerda: "à direita" aponta para fora (esquerda); troca se preciso
    if fora[0][0] > dentro[0][0]: fora, dentro = dentro, fora
    ponta = lambda cx, cy, a0: [(cx + meia * math.cos(a0 + math.pi * i / pontas), cy + meia * math.sin(a0 + math.pi * i / pontas)) for i in range(1, pontas)]
    p_esq, p_dir = ponta(-x, topo, 0), ponta(x, topo, 0)
    contorno = fora + p_dir + dentro[::-1] + p_esq
    tris = []
    for i in range(len(eixo) - 1):
        tris += [(fora[i], fora[i + 1], dentro[i + 1]), (fora[i], dentro[i + 1], dentro[i])]
    for c, p, a, b in (((-x, topo), p_esq, dentro[0], fora[0]), ((x, topo), p_dir, fora[-1], dentro[-1])):
        arco = [a] + p + [b]
        tris += [(c, arco[i], arco[i + 1]) for i in range(len(arco) - 1)]
    d = lambda p: (p[0] + cu, p[1] + cv)
    certo = lambda t: t if (t[1][0] - t[0][0]) * (t[2][1] - t[0][1]) - (t[2][0] - t[0][0]) * (t[1][1] - t[0][1]) > 0 else (t[0], t[2], t[1])
    contorno = [d(p) for p in contorno]
    area = sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(contorno, contorno[1:] + contorno[:1]))
    if area < 0: contorno.reverse()
    return contorno, [certo(tuple(d(p) for p in t)) for t in tris]


def inclinado(graus, y0, z0=0.):
    """leva (u, v, h) para o mundo: chapa inclinada, com a frente mais alta (quem vem atrás vê a face)"""
    s, c = math.sin(math.radians(graus)), math.cos(math.radians(graus))
    return lambda u, v, h: np.array([u, y0 + v * s + h * c, z0 - v * c + h * s])


# ---------- modelos ----------
def simbolo(cor):
    m = Modelo()
    a, b = clarear(cor, .26), rgb(cor)
    m.material('branco', (1, 1, 1), .5)
    m.material('degrade', (1, 1, 1), .45, textura=png(64, 64, lambda x, y: tuple(a[i] + (b[i] - a[i]) * (x + y) / 126 for i in range(3))))
    m.material('lado', escurecer(cor, .28), .5)
    m.material('cor', rgb(cor), .45)
    m.material('ponto', rgb('#93C5FD'), .4)
    L = 3.0
    T = inclinado(34, 1.62)
    # base branca: quadrado de cantos redondos + ponta que mostra o sentido
    m.placa('branco', quadrado(L + .42, .92), 0, .30, T, quadrado(L + .30, .86), .06)
    base = L / 2 + .02
    m.placa('branco', [(-1.02, base), (1.02, base), (0, base + 1.42)], 0, .30, T)
    m.placa('cor', [(-.62, base + .30), (.62, base + .30), (0, base + 1.13)], .28, .46, T, lados='lado')
    uv = lambda u, v: (u / L + .5, .5 - v / L)
    m.placa('degrade', quadrado(L, .75), .28, .58, T, quadrado(L - .12, .69), .06, uv=uv, lados='lado')
    c, t = letra_u(L, .060 * L)
    m.placa('branco', c, .56, .78, T, topo=t)
    m.placa('ponto', disco(.0657 * L, cv=-.03125 * L), .56, .82, T)
    # fundo da chapa (aparece no alto das ladeiras)
    f = quadrado(L + .42, .92)
    for i in range(1, len(f) - 1): m.tri('branco', T(*f[0], 0), T(*f[i + 1], 0), T(*f[i], 0))
    return m


def seta(cor):
    m = Modelo()
    m.material('branco', (1, 1, 1), .5); m.material('claro', clarear(cor, .22), .45); m.material('cor', rgb(cor), .45); m.material('tras', escurecer(cor, .22), .5)
    T = inclinado(24, 1.0)
    m.placa('branco', [(0, 2.95), (-2.35, -2.5), (0, -1.35), (2.35, -2.5)], 0, .28, T, topo=[((0, 2.95), (-2.35, -2.5), (0, -1.35)), ((0, 2.95), (0, -1.35), (2.35, -2.5))])
    p, e, d, n, c = T(0, 2.45, .27), T(-1.9, -2.02, .27), T(1.9, -2.02, .27), T(0, -1.02, .27), T(0, -.35, 1.25)
    m.tri('claro', p, e, c); m.tri('cor', p, c, d); m.tri('tras', e, n, c); m.tri('tras', n, d, c)
    return m


def carroceria(m, estacoes, material):
    """casca lisa: cada estação é (z, [(x, y) da soleira até o meio do teto]); espelha o lado esquerdo"""
    aneis = [[np.array([x, y, z]) for x, y in p] + [np.array([-x, y, z]) for x, y in reversed(p[:-1])] for z, p in estacoes]
    for i, (a, b) in enumerate(zip(aneis, aneis[1:])):
        for j in range(len(a) - 1):
            k = min(j, len(a) - 2 - j)
            # visto de fora, do lado direito: atrás = +z; a ordem abaixo deixa a normal para fora
            m.quad(material(i, k), a[j], a[j + 1], b[j + 1], b[j])
    return aneis


def tampa(m, mat, anel, frente):
    c = sum(anel) / len(anel)
    for a, b in zip(anel, anel[1:] + anel[:1]):
        m.tri(mat, c, *((a, b) if not frente else (b, a)))


def rodas(m, x, zs, r=.33, l=.24):
    for z in zs:
        for s in (-1, 1):
            m.cilindro_x('pneu', s * x, r, z, r, l, 18, .035)
            m.cilindro_x('aro', s * (x + l / 2 - .02), r, z, r * .58, .07, 12)


def logo_atras(m, mat, lado, y, z, ponto=None):
    T = lambda u, v, h: np.array([u, y + v, z + h])
    c, t = letra_u(lado, .062 * lado, 10, 4)
    m.placa(mat, c, 0, .03, T, topo=t)
    if ponto: m.placa(ponto, disco(.0657 * lado, 14, cv=-.03125 * lado), 0, .035, T)


def basicos(m, cor):
    m.material('pintura', rgb(cor), .38); m.material('vidro', rgb('#0B1220'), .15); m.material('pneu', rgb('#15181E'), .9); m.material('aro', rgb('#C7CED8'), .4)
    m.material('luz', rgb('#FF2A23'), .4, brilho=rgb('#E0201A')); m.material('farol', rgb('#FFF6D6'), .3, brilho=rgb('#B9AE88')); m.material('branco', (1, 1, 1), .5)
    m.material('escuro', rgb('#1B2029'), .8); m.material('ponto', rgb('#93C5FD'), .4); m.material('placa', rgb('#DDE3EA'), .6)


def carro(cor):
    m = Modelo(); basicos(m, cor)
    # (z, meia largura embaixo, meia largura no ombro, altura do ombro, meia largura em cima, altura em cima, altura no meio)
    est = [(-2.10, .60, .66, .50, .50, .60, .62), (-2.02, .74, .80, .58, .62, .70, .73), (-1.55, .82, .90, .74, .66, .84, .88), (-1.00, .84, .93, .84, .68, .93, .97),
           (-.30, .85, .94, .88, .60, 1.38, 1.42), (.25, .85, .94, .90, .62, 1.45, 1.50), (.95, .85, .94, .91, .60, 1.43, 1.48), (1.25, .85, .93, .92, .58, 1.38, 1.42),
           (1.86, .83, .91, .92, .66, 1.00, 1.03), (2.02, .80, .88, .90, .64, .93, .95), (2.10, .72, .80, .82, .58, .84, .85)]
    perfil = lambda e: [(e[1], .22), (e[1] + .06, .34), (e[2], .55 if e[3] > .6 else e[3] - .06), (e[2] - .01, e[3] - .03), (e[2] - .07, e[3] + .03), (e[4], e[5]), (e[4] * .55, e[6] - .01), (0, e[6])]

    def mat(i, k):
        if k == 0: return 'escuro'
        if i == 3 and k >= 4: return 'vidro'                       # para-brisa
        if i == 7 and k >= 4: return 'vidro'                       # vidro de trás
        if i in (4, 5) and k == 4: return 'vidro'                  # vidros laterais
        return 'pintura'
    an = carroceria(m, [(e[0], perfil(e)) for e in est], mat)
    tampa(m, 'pintura', an[0], True); tampa(m, 'pintura', an[-1], False)
    m.caixa('escuro', -.80, .80, .20, .40, 1.98, 2.15)
    for s in (-1, 1):
        x = sorted((s * .46, s * .82))
        m.caixa('luz', *x, .68, .82, 1.96, 2.125)
        x = sorted((s * .44, s * .74)); m.caixa('farol', *x, .54, .65, -2.12, -1.98)
        x = sorted((s * .92, s * 1.07)); m.caixa('pintura', *x, .90, 1.02, -.62, -.44)     # retrovisor
    m.caixa('placa', -.24, .24, .45, .57, 2.09, 2.135)
    logo_atras(m, 'branco', .52, .745, 2.095)
    rodas(m, .84, (-1.32, 1.32))
    return m


def furgao(cor):
    m = Modelo(); basicos(m, cor)
    est = [(-2.55, .70, .76, .62, .60, .74, .76), (-2.45, .84, .92, .80, .72, .92, .96), (-2.00, .90, .98, 1.02, .78, 1.14, 1.18), (-1.35, .92, 1.0, 1.10, .80, 1.96, 2.02),
           (-1.05, .92, 1.0, 1.10, .84, 2.10, 2.16), (2.38, .92, 1.0, 1.10, .84, 2.12, 2.18), (2.50, .90, .97, 1.10, .80, 2.05, 2.10)]
    perfil = lambda e: [(e[1], .26), (e[1] + .07, .40), (e[2], .70 if e[3] > .9 else e[3] - .08), (e[2], e[3] - .02), (e[2] - .02, e[3] + .04), (e[4] + .05, e[5] - .08), (e[4] - .08, e[5]), (0, e[6])]
    mat = lambda i, k: 'escuro' if k == 0 else 'vidro' if i == 2 and k >= 4 else 'pintura'
    an = carroceria(m, [(e[0], perfil(e)) for e in est], mat)
    tampa(m, 'pintura', an[0], True); tampa(m, 'pintura', an[-1], False)
    for s in (-1, 1):                                              # janelas da frente
        x = sorted((s * .93, s * 1.005)); m.caixa('vidro', *x, 1.20, 1.72, -1.25, -.45)
        x = sorted((s * .10, s * .70)); m.caixa('vidro', *x, 1.50, 1.88, 2.46, 2.525)       # vidros das portas de trás
        x = sorted((s * .80, s * .95)); m.caixa('luz', *x, .82, 1.32, 2.42, 2.545)
        x = sorted((s * .50, s * .84)); m.caixa('farol', *x, .66, .82, -2.58, -2.42)
        x = sorted((s * .98, s * 1.18)); m.caixa('escuro', *x, 1.18, 1.48, -1.50, -1.38)
    m.caixa('escuro', -.92, .92, .24, .46, 2.40, 2.58)
    m.caixa('escuro', -.012, .012, .50, 2.00, 2.48, 2.515)
    m.caixa('placa', -.26, .26, .52, .65, 2.49, 2.535)
    logo_atras(m, 'branco', 1.25, 1.07, 2.50, 'ponto')
    rodas(m, .90, (-1.62, 1.55), .36, .26)
    return m


def moto(cor):
    m = Modelo(); basicos(m, cor)
    m.material('roupa', rgb('#243044'), .8); m.material('capacete', (1, 1, 1), .3)
    for z in (-.78, .72):
        m.cilindro_x('pneu', 0, .33, z, .33, .15, 20, .05); m.cilindro_x('aro', 0, .33, z, .19, .16, 12)
    m.barra('escuro', (0, .34, -.78), (0, 1.02, -.50), .09, .06, .05, .05)               # garfo
    m.barra('pintura', (0, .84, -.46), (0, .78, .02), .15, .19, .15, .12)                # tanque
    m.barra('escuro', (0, .80, .02), (0, .84, .62), .17, .13, .06, .05)                  # banco
    m.barra('escuro', (0, .50, -.30), (0, .48, .45), .13, .12, .17, .14)                 # motor
    m.barra('pintura', (0, .74, .45), (0, .80, .92), .13, .08, .07, .04)                 # rabeta
    m.caixa('escuro', -.42, .42, 1.03, 1.08, -.46, -.41)                                  # guidão
    m.caixa('farol', -.10, .10, .86, 1.00, -.66, -.56)
    m.caixa('luz', -.13, .13, .70, .78, .90, .97)
    m.caixa('placa', -.10, .10, .52, .64, .93, .955)
    for s in (-1, 1):
        m.barra('roupa', (s * .15, .90, .22), (s * .25, .72, -.22), .085, .075, .09, .08)     # coxa
        m.barra('roupa', (s * .25, .72, -.22), (s * .22, .30, .06), .07, .055, .075, .06)     # perna
        m.barra('pintura', (s * .24, 1.40, .00), (s * .36, 1.18, -.16), .07, .055, .065, .055)  # braço
        m.barra('roupa', (s * .36, 1.18, -.16), (s * .36, 1.08, -.42), .05, .045, .05, .045)
    m.barra('pintura', (0, .88, .22), (0, 1.47, .02), .17, .235, .12, .13)                # tronco (colete da cor escolhida)
    m.barra('branco', (0, 1.17, .125), (0, 1.22, .105), .212, .216, .134, .135)           # faixa do colete
    m.esfera('capacete', (0, 1.68, -.03), .165, 16, 10, (1, 1.04, 1.12))
    m.caixa('vidro', -.115, .115, 1.63, 1.74, -.225, -.12)
    # baú com o símbolo
    T = lambda u, v, h: np.array([u, 1.13 + v, .50 + h])
    m.placa('pintura', quadrado(.50, .07, 4, a=.44), 0, .42, T, quadrado(.46, .05, 4, a=.40), .02)
    f = quadrado(.50, .07, 4, a=.44)
    for i in range(1, len(f) - 1): m.tri('pintura', T(*f[0], 0), T(*f[i + 1], 0), T(*f[i], 0))
    logo_atras(m, 'branco', .58, 1.135, .92, 'ponto')
    return m


def destino():
    """pino em pé, igual dos dois lados; o app vira a face para quem está chegando"""
    m = Modelo()
    m.material('branco', (1, 1, 1), .5); m.material('cor', rgb('#0F7A55'), .45); m.material('lado', escurecer('#0F7A55', .25), .5)
    for s in (1, -1):
        T = lambda u, v, h, s=s: np.array([s * u, v, s * h])
        m.placa('branco', pino(1.50, 3.60, .25), 0, .26, T, pino(1.44, 3.60, .35), .05)
        m.placa('cor', pino(1.24, 3.60, .78), .24, .42, T, pino(1.18, 3.60, .88), .05, lados='lado')
        m.placa('branco', disco(.56, 26, cv=3.60), .40, .48, T)
    return m


MODELOS = {'ubetec': simbolo, 'seta': seta, 'carro': carro, 'furgao': furgao, 'moto': moto}

if __name__ == '__main__':
    os.makedirs(SAIDA, exist_ok=True)
    total = 0
    for nome, f in MODELOS.items():
        for cor, h in CORES.items():
            p = os.path.join(SAIDA, f'{nome}_{cor}.glb')
            n = f(h).salvar(p); total += os.path.getsize(p)
            if cor == 'azul': print(f'{nome}: {n} triângulos, {os.path.getsize(p) / 1024:.0f} KB')
    p = os.path.join(SAIDA, 'destino.glb')
    print(f'destino: {destino().salvar(p)} triângulos, {os.path.getsize(p) / 1024:.0f} KB'); total += os.path.getsize(p)
    print(f'{len(MODELOS) * len(CORES) + 1} arquivos, {total / 1024:.0f} KB')
