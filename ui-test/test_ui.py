"""Prova l'interfaccia in Chromium con un finto telefono: percorsi principali, testo tagliato, errori JavaScript."""
import http.server, threading, pathlib, sys, io, re, math
from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/www"; SHOTS = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else None

def disc(seed):
    im = Image.new("RGB", (320, 320), (150, 150, 146)); d = ImageDraw.Draw(im); c = [(196,160,84),(184,190,192),(190,122,82)][seed % 3]
    d.ellipse((4,4,316,316), fill=c); d.ellipse((20,20,300,300), outline=tuple(int(x*.7) for x in c), width=5)
    for i in range(3 + seed % 5): a = i * 6.28 / (3 + seed % 5); d.ellipse((160+70*math.cos(a)-24,160+70*math.sin(a)-24,160+70*math.cos(a)+24,160+70*math.sin(a)+24), fill=tuple(int(x*.8) for x in c))
    b = io.BytesIO(); im.save(b, "PNG"); return b.getvalue()

class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        p = self.path.split("?")[0]
        if p.startswith("/files/"): b, t = disc(sum(map(ord, p))), "image/png"
        else:
            f = ROOT / p.lstrip("/")
            if not f.is_file(): self.send_response(404); self.end_headers(); return
            b, t = f.read_bytes(), {"html":"text/html","js":"text/javascript","css":"text/css","json":"application/json"}[f.suffix[1:]]
        self.send_response(200); self.send_header("Content-Type", t); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)

MOCK = """
window.M = {saved:null, log:[], coins:%s, status:%s};
const RES={f:'photos/a.jpg',b:'photos/b.jpg',warn:[],cand:[
 {id:'itl-100-minerva',conf:2,degO:12,degR:98,offO:.02,offR:.08,years:[{y:1974,sure:true},{y:1979,sure:false}],cmpO:['w/a.jpg','refs/a.jpg'],cmpR:['w/b.jpg','refs/b.jpg']},
 {id:'itl-100-minerva-r',conf:1,years:[]},{id:'itl-50-vulcano',conf:0,years:[]},{id:'eur-pt-1e-1',conf:1,degO:0,degR:0,map:'old',years:[{y:2008,sure:true}]},{id:'eur-it-2c-1',conf:1,backDen:'1c',years:[{y:2002,sure:true}]}]};
window.MoneteNative={call(id,m,a){a=JSON.parse(a);M.log.push([m,a]);let v=null;
 if(m==='load')v={coins:M.saved?M.saved.coins:M.coins,none:{}}; if(m==='status')v=M.status;
 if(m==='save')M.saved=JSON.parse(JSON.stringify(a));
 if(m==='refs')v={refs:M.status.state==='ok'?{'itl-100-minerva':{O:'refs/a.jpg',R:'refs/b.jpg'},'itl-50-vulcano':{X:'refs/c.jpg'},'eur-it-2e-1':{O:'refs/d.jpg'},'eur-it-1e-1':{O:'refs/e.jpg'}}:{},comm:M.status.state==='ok'?[{id:'c-2024-it-1',c:'IT',y:2024,n:'Rita Levi-Montalcini',tir:'3 milioni di pezzi'},{id:'c-2008-de-1',c:'DE',y:2008,n:'Amburgo, chiesa di San Michele'}]:[]};
 if(m==='shoot'||m==='pick')v={front:'x',back:'y',guided:m==='shoot'}; if(m==='prepare')v={f:'photos/n.jpg',b:'photos/m.jpg'}; if(m==='recognize')v=JSON.parse(JSON.stringify(RES)); if(m==='credits')v=['Banca centrale europea'];
 if(m==='setup')setTimeout(()=>__e('setup',{state:'run',step:'Immagini delle monete',n:210,tot:930}),20);
 setTimeout(()=>__r(id,true,v),5)}};
"""
bad = []
def ok(c, m): print(("  ok  " if c else "  KO  ") + m); (None if c else bad.append(m))

srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start(); URL = f"http://127.0.0.1:{srv.server_port}/index.html"
COINS = '[{id:"a1",t:"itl-100-minerva",y:1956,m:"R",q:2,g:"BB",f:"photos/1.jpg",b:"photos/2.jpg",chk:{}},{id:"a2",t:"eur-it-2e-1",y:2002,m:"R",q:1},{id:"a3",t:"chf-5f-5",y:1990,q:1},{id:"a4",t:"itl-200-lavoro",y:1978,q:1,m:"R"},{id:"a5",t:"c-2008-de-1",y:2008,m:"F",q:1}]'
with sync_playwright() as pw:
    br = pw.chromium.launch()
    def page(coins, status, dark=False, w=390, h=844):
        cx = br.new_context(viewport={"width": w, "height": h}, device_scale_factor=2, color_scheme="dark" if dark else "light", locale="it-IT"); p = cx.new_page()
        p.on("pageerror", lambda e: bad.append("errore JavaScript: " + str(e))); p.on("console", lambda m: m.type == "error" and bad.append("console: " + m.text))
        p.add_init_script(MOCK % (coins, status)); p.goto(URL); p.wait_for_function("window.__ready||document.querySelector('.note')"); return p
    def wide(p, n):
        o = p.evaluate("[...document.querySelectorAll('#view *,#sheet *')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&r.right>innerWidth+1&&!e.closest('.cand')}).length"); ok(o == 0, f"{n}: niente esce dallo schermo")
        s = p.evaluate("[...document.querySelectorAll('button')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&(r.height<40)}).map(e=>e.textContent.trim().slice(0,20))"); ok(not s, f"{n}: pulsanti abbastanza grandi {s[:3]}")
    def shot(p, n):
        if SHOTS: p.wait_for_timeout(120); p.screenshot(path=str(SHOTS / f"{n}.png"))

    p = page("[]", "{state:'no'}"); ok(p.locator("#shoot").is_disabled(), "senza immagini la foto è disattivata"); wide(p, "primo avvio"); shot(p, "1-primo-avvio")
    p.click("text=Scarica le immagini"); p.wait_for_selector("text=210 di 930"); ok(True, "avanzamento dello scaricamento visibile")
    p.click("[data-tab=album]"); ok(p.locator("[data-country]").count() == 25, f"25 paesi euro: {p.locator('[data-country]').count()}")

    p = page(COINS, "{state:'ok',refs:912}"); shot(p, "2-foto"); wide(p, "foto")
    p.click("#shoot"); p.wait_for_selector(".cand"); t = p.inner_text("#view"); wide(p, "risultato"); shot(p, "3-risultato")
    ok("È questa" in t and p.input_value("#fy") == "1974", "tipo e anno proposti")
    ok("Asse ruotato di circa 70°" in t, "asse ruotato segnalato (lire, retro capovolto)"); ok("decentrato sul retro" in t, "conio decentrato segnalato")
    p.locator("#view").evaluate("e=>e.scrollTop=e.scrollHeight"); shot(p, "4-risultato-errori")
    p.click("text=Confronta con una moneta"); wide(p, "confronto"); shot(p, "5-confronto"); p.click("[data-side=R]"); ok(p.locator(".cmp").count() == 1, "confronto fronte e retro"); p.click("[data-close]")
    p.click("[data-cand=eur-pt-1e-1]"); t = p.inner_text("#view"); ok("Mappa dell'Europa inattesa" in t and "1 euro Portogallo 2008" in t, "mappa vecchia su 1 euro 2008 segnalata")
    p.click("[data-cand=eur-it-2c-1]"); t = p.inner_text("#view"); ok("due lati indicano valori diversi" in t and "Mole" in t, "centesimo con la Mole segnalato")
    p.click("[data-chk=it-1c-mole][data-v=si]"); p.click("text=Salva nell'album"); p.wait_for_selector("text=nell'album, è un tipo nuovo")
    s = p.evaluate("M.saved.coins.at(-1)"); ok(s["t"] == "eur-it-2c-1" and s["y"] == 2002 and "it-1c-mole" in s["err"], "moneta salvata con l'errore"); ok("learn" in p.evaluate("M.log.map(x=>x[0])"), "la foto confermata serve per i riconoscimenti futuri")
    p.click("[data-tab=album]"); wide(p, "album euro"); shot(p, "6-album-euro"); p.click("[data-country=IT]"); wide(p, "Italia"); shot(p, "7-album-italia")
    ok(p.locator(".slot").count() == 9 and p.locator(".well.own").count() == 2, "Italia: 8 tagli più una commemorativa, 2 possedute"); p.click("[data-show=manca]"); ok(p.locator(".well.own").count() == 0 and p.locator(".slot").count() == 7, "filtro mancanti"); p.click("[data-show=tutte]")
    p.evaluate("__back()"); p.click("[data-area=ITL]"); wide(p, "album lire"); shot(p, "8-album-lire"); p.click("[data-type=itl-100-minerva]"); wide(p, "scheda tipo"); shot(p, "9-scheda")
    ok(p.locator(".years button").count() == 35 and p.locator(".years .h").count() == 1, "35 anni della 100 lire Minerva, 1 posseduto"); p.click(".years button:has-text('1960')"); ok(p.input_value("#fy") == "1960" and "Ti mancava" in p.inner_text("#view"), "aggiunta a mano da un anno mancante"); p.click('text=Aggiungi le foto'); p.wait_for_selector('.pic.big'); ok(True, 'foto aggiunte a una moneta inserita a mano'); p.click("text=Salva nell'album"); p.wait_for_function('M.log.some(x=>x[0]==="learn"&&x[1].t==="itl-100-minerva")')
    p.click("[data-area=CHF]"); wide(p, "album franchi"); shot(p, "10-album-franchi")
    p.click("[data-tab=errori]"); t = p.inner_text("#view"); wide(p, "errori"); shot(p, "11-errori"); ok("200 lire 1978 con la mezzaluna" in t and "Amburgo" in t.split("Tutti")[0], "monete della collezione da controllare")
    p.click("[data-err=l5-1969]"); wide(p, "dettaglio errore"); shot(p, "12-errore"); p.click("[data-close]")
    p.click("[data-tab=altro]"); wide(p, "altro"); shot(p, "13-altro"); p.click("text=Condividi l'elenco"); m = p.evaluate("M.log.at(-1)[1].text"); ok("100 lire Minerva: 1955, 1957" in m and "1960" not in m.split("100 lire Minerva:")[1].split("\n")[0], "elenco mancanti corretto")
    p.click("[data-tab=album]"); p.click("text=Cerca"); p.fill("#q", "2 euro dante"); ok(p.locator("[data-hit]").count() == 1, "ricerca per nome"); p.fill("#q", "20 centesimi svizzera"); ok(p.locator("[data-hit]").count() == 3, "ricerca per valore e paese")
    p.click("[data-close]"); ok(p.evaluate("[mapAnomaly(S.types.get('eur-it-2e-1'),2007,'old'),mapAnomaly(S.types.get('eur-de-2e-1'),2007,'new'),mapAnomaly(S.types.get('eur-fi-2e-1'),2006,'new')]")[2] is not None, "regola delle mappe: Finlandia 2006 anomala")
    ok(p.evaluate("[axisOf(S.types.get('chf-1f-3'),1981),axisOf(S.types.get('chf-1f-3'),1982),axisOf(S.types.get('chf-10r-2'),1970)].join()") == "C,M,M", "orientamento dei franchi prima e dopo il 1982")
    p = page(COINS, "{state:'ok',refs:912}", dark=True); p.click("#shoot"); p.wait_for_selector(".cand"); shot(p, "14-scuro"); p = page(COINS, "{state:'ok',refs:912}", w=320, h=640); wide(p, "schermo piccolo"); p.click("#shoot"); p.wait_for_selector(".cand"); wide(p, "risultato, schermo piccolo"); p.click("[data-tab=album]"); wide(p, "album, schermo piccolo")
    br.close()
print("TUTTO OK" if not bad else "PROBLEMI:\n" + "\n".join(bad)); sys.exit(bool(bad))
