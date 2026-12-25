"""Genera app/src/main/assets/www/catalog.json ed errors.json.

Le commemorative da 2 euro NON sono qui: l'app le legge dalle pagine della BCE.
sure=1  -> elenco anni affidabile: l'album conta gli anni mancanti
sure=0  -> gli anni sono solo l'intervallo del tipo: l'album non li conta come mancanti
unsure  -> singoli anni che potrebbero non esistere (non contati)
"""
import json, pathlib
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/www"
T = []
def rng(*a):
    o = []
    for x in a: o += range(x[0], x[1] + 1) if isinstance(x, tuple) else [x]
    return o

# ---------------------------------------------------------------- EURO
DEN = [("1c",1,16.25,2.30),("2c",2,18.75,3.06),("5c",5,21.25,3.92),("10c",10,19.75,4.10),
       ("20c",20,22.25,5.74),("50c",50,24.25,7.80),("1e",100,23.25,7.50),("2e",200,25.75,8.50)]
METAL = {"1c":"rame","2c":"rame","5c":"rame","10c":"ottone","20c":"ottone","50c":"ottone","1e":"bimetallica","2e":"bimetallica"}
G = lambda a,b,c: [a]*3+[b]*3+[c]*2
E2 = lambda a,b,c,d: [a]*3+[b]*3+[c,d]
EU = {
 "AD":("Andorra",[(2014,None,"",E2("Camoscio e gipeto","Chiesa di Santa Coloma","Casa de la Vall","Stemma di Andorra"))]),
 "AT":("Austria",[(2002,None,"",["Genziana","Stella alpina","Primula","Duomo di Santo Stefano","Belvedere","Palazzo della Secessione","Mozart","Bertha von Suttner"])]),
 "BE":("Belgio",[(1999,2007,"Alberto II, prima serie",["Alberto II"]*8),(2008,2013,"Alberto II, seconda serie",["Alberto II"]*8),(2014,None,"Filippo",["Filippo"]*8)]),
 "BG":("Bulgaria",[(2026,None,"",E2("Cavaliere di Madara","Cavaliere di Madara","San Giovanni di Rila","Paisij di Hilendar"))]),
 "CY":("Cipro",[(2008,None,"",G("Mufloni","Nave di Kyrenia","Idolo di Pomos"))]),
 "HR":("Croazia",[(2023,None,"",E2("HR in glagolitico","Nikola Tesla","Martora","Mappa della Croazia"))]),
 "EE":("Estonia",[(2011,None,"",["Mappa dell'Estonia"]*8)]),
 "FI":("Finlandia",[(1999,None,"",E2("Leone araldico","Leone araldico","Cigni in volo","Camemoro"))]),
 "FR":("Francia",None),
 "DE":("Germania",[(2002,None,"",G("Ramo di quercia","Porta di Brandeburgo","Aquila federale"))]),
 "GR":("Grecia",[(2002,None,"",["Trireme","Corvetta","Petroliera","Rigas Fereos","Ioannis Kapodistrias","Eleftherios Venizelos","Civetta di Atene","Ratto d'Europa"])]),
 "IE":("Irlanda",[(2002,None,"",["Arpa celtica"]*8)]),
 "IT":("Italia",[(2002,None,"",["Castel del Monte","Mole Antonelliana","Colosseo","Nascita di Venere","Forme uniche di Boccioni","Marco Aurelio","Uomo vitruviano","Dante Alighieri"])]),
 "LV":("Lettonia",[(2014,None,"",G("Piccolo stemma","Grande stemma","Fanciulla lettone"))]),
 "LT":("Lituania",[(2015,None,"",["Vytis, il cavaliere"]*8)]),
 "LU":("Lussemburgo",[(2002,None,"",["Granduca Enrico"]*8)]),
 "MT":("Malta",[(2008,None,"",G("Tempio di Mnajdra","Stemma di Malta","Croce di Malta"))]),
 "MC":("Monaco",[(2001,2005,"Ranieri III",E2("Stemma","Sigillo","Ranieri e Alberto","Ranieri III")),(2006,2024,"Alberto II",G("Stemma","Monogramma","Alberto II")),(2025,None,"Nuova serie",["Nuova serie"]*8)]),
 "NL":("Paesi Bassi",[(1999,2013,"Beatrice",["Regina Beatrice"]*8),(2014,None,"Guglielmo Alessandro",["Re Guglielmo Alessandro"]*8)]),
 "PT":("Portogallo",[(2002,None,"",G("Sigillo reale del 1134","Sigillo reale del 1142","Sigillo reale del 1144"))]),
 "SM":("San Marino",[(2002,2016,"Prima serie",["Terza torre","Statua della Libertà","Prima torre","Basilica","San Marino","Tre torri","Stemma","Palazzo Pubblico"]),(2017,None,"Seconda serie",["Seconda serie"]*8)]),
 "SK":("Slovacchia",[(2009,None,"",G("Monte Kriváň","Castello di Bratislava","Doppia croce"))]),
 "SI":("Slovenia",[(2007,None,"",["Cicogna","Pietra del principe","Seminatore","Progetto di Plečnik","Cavalli lipizzani","Monte Triglav","Primož Trubar","France Prešeren"])]),
 "ES":("Spagna",[(1999,2009,"Juan Carlos I, prima serie",G("Cattedrale di Santiago","Cervantes","Juan Carlos I")),(2010,2014,"Juan Carlos I, seconda serie",G("Cattedrale di Santiago","Cervantes","Juan Carlos I")),(2015,None,"Felipe VI",G("Cattedrale di Santiago","Cervantes","Felipe VI"))]),
 "VA":("Vaticano",[(2002,2005,"Giovanni Paolo II",["Giovanni Paolo II"]*8),(2005,2005,"Sede vacante",["Sede vacante"]*8),(2006,2013,"Benedetto XVI",["Benedetto XVI"]*8),(2014,2016,"Francesco",["Francesco"]*8),(2017,None,"Stemma",["Stemma papale"]*8)]),
}
FR = {**{d:[(1999,None,"","Marianna")] for d in ("1c","2c","5c")},
      "10c":[(1999,2023,"","Seminatrice"),(2024,None,"Donne di Francia","Simone Veil")],
      "20c":[(1999,2023,"","Seminatrice"),(2024,None,"Donne di Francia","Joséphine Baker")],
      "50c":[(1999,2023,"","Seminatrice"),(2024,None,"Donne di Francia","Marie Curie")],
      "1e":[(1999,2021,"","Albero"),(2022,None,"Nuovo albero","Albero, nuova versione")],
      "2e":[(1999,2021,"","Albero"),(2022,None,"Nuovo albero","Albero, nuova versione")]}
for cc,(name,series) in EU.items():
    for i,(d,v,mm,g) in enumerate(DEN):
        ser = [(a,b,s,n) for a,b,s,n in FR[d]] if cc=="FR" else [(a,b,s,n[i]) for a,b,s,n in series]
        for k,(a,b,s,n) in enumerate(ser):
            t = dict(id=f"eur-{cc.lower()}-{d}-{k+1}",a="EUR",c=cc,d=d,v=v,n=n,s=s,from_=a,to=b,mm=mm,g=g,met=METAL[d],ax="M",sure=0)
            if cc=="DE": t["mints"]=["A","D","F","G","J"]
            T.append(t)

# ---------------------------------------------------------------- LIRE (Repubblica)
def lira(id,v,n,years,mm,g,met,unsure=(),kw=None,**x):
    T.append(dict(id="itl-"+id,a="ITL",c="IT",d=f"{v}l",v=v,n=n,s="",years=years,from_=years[0],to=years[-1],mm=mm,g=g,met=met,ax="C",sure=1,
                  **({"unsure":list(unsure)} if unsure else {}),**({"kw":kw} if kw else {}),mint="R",**x))
lira("1-arancia",1,"Arancia",rng((1946,1950)),21.6,1.25,"alluminio")
lira("1-cornucopia",1,"Cornucopia",rng((1951,1959),(1968,1970),(1980,2001)),17.2,.62,"alluminio",sets=rng((1968,1970),(1980,2001)))
lira("2-spiga",2,"Spiga",rng((1946,1950)),24.1,1.75,"alluminio")
lira("2-ulivo",2,"Ulivo",rng((1953,1959),(1968,1970),(1980,2001)),18.3,.8,"alluminio",sets=rng((1968,1970),(1980,2001)))
lira("5-uva",5,"Uva",rng((1946,1950)),26.7,2.5,"alluminio")
lira("5-delfino",5,"Delfino",rng((1951,1956),(1966,2001)),20.2,1.0,"alluminio",sets=rng((1998,2001)))
lira("10-pegaso",10,"Pegaso",rng((1946,1950)),29,3.0,"alluminio")
lira("10-spighe",10,"Spighe",rng((1951,1956),(1965,2001)),23.25,1.6,"alluminio",sets=[2000,2001])
lira("20-quercia",20,"Ramo di quercia",rng((1957,1959),(1968,2001)),21.25,3.6,"ottone",sets=[2000,2001])
lira("50-vulcano",50,"Vulcano",rng((1954,1989)),24.8,6.25,"acciaio")
lira("50-vulcano-r",50,"Vulcano, formato ridotto",rng((1990,1995)),17,2.7,"acciaio")
lira("50-turrita",50,"Italia turrita",rng((1996,2001)),19.2,4.5,"cupronichel",sets=[2000,2001])
lira("100-minerva",100,"Minerva",rng((1955,1989)),27.8,8.0,"acciaio")
lira("100-minerva-r",100,"Minerva, formato ridotto",rng((1990,1992)),18.3,3.3,"acciaio")
lira("100-turrita",100,"Italia turrita",rng((1993,2001)),22,4.5,"cupronichel",sets=[2000,2001])
lira("100-marconi",100,"Guglielmo Marconi",[1974],27.8,8,"acciaio",kw=["marconi"],com=1)
lira("100-fao79",100,"FAO",[1979],27.8,8,"acciaio",kw=["fao"],com=1)
lira("100-livorno",100,"Accademia navale di Livorno",[1981],27.8,8,"acciaio",kw=["livorno","navale"],com=1)
lira("100-fao95",100,"50 anni della FAO",[1995],22,4.5,"cupronichel",kw=["fao"],com=1)
lira("200-lavoro",200,"Lavoro",rng((1977,2001)),24,5,"ottone",unsure=[1989,1990,1993,1994,1996,1997],sets=[2000,2001])
for y,k,n in [(1980,["montessori","fao"],"Maria Montessori, FAO"),(1981,["alimentazione","lubin","fao"],"Giornata dell'alimentazione"),(1989,["taranto"],"Arsenale di Taranto"),
              (1990,["consiglio"],"Consiglio di Stato"),(1992,["genova"],"Genova 1992"),(1993,["aeronautica"],"Aeronautica militare"),
              (1994,["carabinieri"],"Arma dei Carabinieri"),(1996,["finanza"],"Accademia della Guardia di Finanza"),(1997,["lega"],"Lega navale")]:
    lira(f"200-{k[0]}",200,n,[y],24,5,"ottone",kw=k,com=1)
lira("500-caravelle",500,"Caravelle",rng((1958,1961),(1964,1970),(1980,2001)),29.3,11,"argento",kw=["caravel","caravelle","caravels","silver","argento"],sets=rng((1968,1970),(1980,2001)))
lira("500-unita",500,"Unità d'Italia",[1961],29.3,11,"argento",kw=["unità","unita","unification"],com=1)
lira("500-dante",500,"Dante",[1965],29.3,11,"argento",kw=["dante"],com=1)
lira("500-quirinale",500,"Piazza del Quirinale",rng((1982,2001)),25.8,6.8,"bimetallica",unsure=[1994,1996,1997,1998,1999],sets=[2000,2001])
for y,k,n in [(1993,["banca"],"Banca d'Italia"),(1994,["pacioli"],"Luca Pacioli"),(1996,["istat"],"ISTAT"),(1997,["polizia"],"Polizia stradale"),
              (1998,["ifad"],"IFAD"),(1999,["parlamento","elezioni"],"Parlamento europeo")]:
    lira(f"500-{k[0]}",500,n,[y],25.8,6.8,"bimetallica",kw=k,com=1)
lira("1000-roma",1000,"Roma capitale",[1970],31.4,14.6,"argento",kw=["roma"],com=1)
lira("1000-europa",1000,"Italia e mappa dell'Europa",rng((1997,2001)),27,8.8,"bimetallica",sets=[1999,2000,2001])

# ---------------------------------------------------------------- FRANCHI
def chf(id,d,v,n,a,b,mm,g,met,**x):
    T.append(dict(id="chf-"+id,a="CHF",c="CH",d=d,v=v,n=n,s=x.pop("s",""),from_=a,to=b,mm=mm,g=g,met=met,ax=x.pop("ax","?"),sure=0,**x))
chf("1r-1","1r",1,"Croce, bronzo",1850,1941,16,1.5,"rame"); chf("1r-2","1r",1,"Croce, zinco",1942,1946,16,1.2,"zinco"); chf("1r-3","1r",1,"Croce e spiga",1948,2006,16,1.5,"rame")
chf("2r-1","2r",2,"Croce, bronzo",1850,1941,20,2.5,"rame"); chf("2r-2","2r",2,"Croce, zinco",1942,1946,20,2.4,"zinco"); chf("2r-3","2r",2,"Croce e spiga",1948,1974,20,3,"rame")
chf("5r-1","5r",5,"Stemma, biglione",1850,1877,17.15,1.67,"biglione"); chf("5r-2","5r",5,"Libertas, argentata",1879,1980,17.15,2,"cupronichel",ax="M"); chf("5r-3","5r",5,"Libertas, dorata",1981,None,17.15,1.8,"ottone",ax="M")
chf("10r-1","10r",10,"Stemma, biglione",1850,1876,19.15,2.5,"biglione"); chf("10r-2","10r",10,"Libertas",1879,None,19.15,3,"cupronichel",ax="M")
chf("20r-1","20r",20,"Stemma, biglione",1850,1859,21.05,3.25,"biglione"); chf("20r-2","20r",20,"Libertas, nichel",1881,1938,21.05,4,"nichel",ax="M"); chf("20r-3","20r",20,"Libertas, cupronichel",1939,None,21.05,4,"cupronichel",ax="M")
for d,v,mm,g,ag in [("50r",50,18.2,2.2,2.5),("1f",100,23.2,4.4,5.0),("2f",200,27.4,8.8,10.0)]:
    chf(d+"-1",d,v,"Elvezia seduta",1850,{"50r":1851,"1f":1861,"2f":1863}[d],mm,ag,"argento")
    chf(d+"-2",d,v,"Elvezia in piedi, argento",1874 if d=="2f" else 1875,1967,mm,ag,"argento",ax="C")
    chf(d+"-3",d,v,"Elvezia, 22 stelle",1968,1982,mm,g,"cupronichel",ax="C")
    chf(d+"-4",d,v,"Elvezia, 23 stelle",1983,None,mm,g,"cupronichel",ax="M")
chf("5f-1","5f",500,"Elvezia seduta",1850,1874,37,25,"argento"); chf("5f-2","5f",500,"Testa di Libertas",1888,1916,37,25,"argento")
chf("5f-3","5f",500,"Pastore alpino, grande",1922,1928,37,25,"argento"); chf("5f-4","5f",500,"Pastore alpino, argento",1931,1969,31.45,15,"argento",ax="C")
chf("5f-5","5f",500,"Pastore alpino",1968,None,31.45,13.2,"cupronichel",ax="C")
chf("10fo-1","10fo",1000,"Marengo Vreneli",1911,1922,19,3.22,"oro"); chf("20fo-1","20fo",2000,"Marengo Elvezia",1883,1896,21,6.45,"oro"); chf("20fo-2","20fo",2000,"Marengo Vreneli",1897,1949,21,6.45,"oro")
for y,n in [(1936,"Prestito per la difesa"),(1939,"Battaglia di Laupen"),(1939,"Esposizione nazionale"),(1941,"650 anni della Confederazione"),(1944,"San Giacomo sulla Birsa"),
            (1948,"Costituzione federale"),(1963,"Croce Rossa"),(1974,"Revisione della Costituzione"),(1975,"Protezione dei monumenti"),(1976,"Battaglia di Morat"),
            (1977,"Pestalozzi"),(1978,"Henri Dunant"),(1979,"Einstein, ritratto"),(1979,"Einstein, formule"),(1980,"Ferdinand Hodler"),(1981,"Convenzione di Stans"),
            (1982,"Ferrovia del Gottardo"),(1983,"Ernest Ansermet"),(1984,"Auguste Piccard"),(1985,"Anno europeo della musica"),(1986,"Battaglia di Sempach"),
            (1987,"Le Corbusier"),(1988,"Giochi olimpici"),(1989,"Generale Guisan"),(1990,"Gottfried Keller"),(1999,"Fête des Vignerons"),(2000,"Carnevale di Basilea"),
            (2001,"Sechseläuten"),(2002,"Escalade"),(2003,"Chalandamarz")]:
    k=sum(t["id"].startswith(f"chf-5fc-{y}") for t in T)
    chf(f"5fc-{y}-{k+1}","5f",500,n,y,y,31.45,15 if y<1968 else 13.2,"argento" if y<1968 else "cupronichel",com=1,kw=[n.lower().split()[-1]])

for t in T:
    t["from"]=t.pop("from_")
    t["m"]=t.pop("met")
assert len({t["id"] for t in T})==len(T)
COUNTRY={k:v[0] for k,v in EU.items()}; COUNTRY["CH"]="Svizzera"
json.dump({"v":1,"countries":COUNTRY,"types":T},open(OUT/"catalog.json","w"),ensure_ascii=False,separators=(",",":"))

# ---------------------------------------------------------------- ERRORI
# k: errore | variante | normale (sembra un errore ma non lo e')
E=[]
def err(id,k,title,look,why,src,t=None,years=None,mint=None,side=None,rule=None,match=None):
    E.append({x:y for x,y in dict(id=id,k=k,title=title,look=look,why=why,src=src,t=t,years=years,mint=mint,side=side,rule=rule,match=match).items() if y is not None})
S=lambda n,u:[n,u]
err("it-1c-mole","errore","1 centesimo con la Mole Antonelliana","Sul lato italiano c'è la Mole invece di Castel del Monte, e la moneta è grande come un 2 centesimi (18,75 mm invece di 16,25).",
    "Il conio del valore da 1 centesimo fu montato sulla macchina dei 2 centesimi. Si parla di circa 7.000 pezzi, quasi tutti ritirati. È molto falsificata: serve una perizia.",
    [S("Il Post","https://www.ilpost.it/2013/05/23/centesimo-mole/"),S("InvestireOggi","https://www.investireoggi.it/tre-monete-con-errore-di-coniazione-che-gli-ha-dato-valore-da-collezione/")],t=["eur-it-1c-1","eur-it-2c-1"],years=[2002],side="O",rule="mule")
err("de-2e-2008-amburgo","errore","2 euro Amburgo 2008 con la mappa vecchia","Zecca F, lato comune: sulla mappa vecchia si vedono i confini dei singoli Stati; su quella giusta l'Europa è continua, senza confini.",
    "La zecca F di Stoccarda usò per sbaglio il conio vecchio. I cataloghi indicano circa 600.000 pezzi: non è rarissima.",
    [S("Coin-Brothers","https://www.coin-brothers.com/catalog/coin2110")],match={"c":"DE","d":"2e","com":True,"text":"amburgo"},years=[2008],mint="F",side="R",rule="oldmap")
err("pt-1e-2008","errore","1 euro Portogallo 2008 con la mappa vecchia","Lato comune: confini tra gli Stati visibili (mappa vecchia) su una moneta datata 2008.",
    "Coniata con il vecchio lato comune. Le fonti parlano di circa 98.000-107.000 pezzi.",
    [S("Numisquare","https://www.numisquare.com/1-euro-1st-map-mule-2008-5141413570.html"),S("Borsa e Finanza","https://borsaefinanza.it/euro-piu-rari-del-mondo/")],t=["eur-pt-1e-1"],years=[2008],side="R",rule="oldmap")
err("de-20c-2008","errore","20 centesimi Germania 2008 con la mappa vecchia","Lato comune: gli Stati sono separati tra loro (mappa vecchia) invece che uniti.",
    "Citata insieme all'errore portoghese dello stesso anno.",[S("Borsa e Finanza","https://borsaefinanza.it/euro-piu-rari-del-mondo/")],t=["eur-de-20c-1"],years=[2008],side="R",rule="oldmap")
err("fi-2e-2006","errore","2 euro Finlandia 2006 con la mappa nuova","Lato comune: l'Europa è continua e senza confini (mappa nuova) su una moneta datata 2006.",
    "Caso opposto agli altri: conio nuovo usato troppo presto. Circa 55.000 pezzi secondo Numista.",[S("Numista","https://en.numista.com/259433")],t=["eur-fi-2e-1"],years=[2006],side="R",rule="newmap")
err("es-2e-2009","variante","2 euro Spagna 2009 con le stelle grandi","Moneta per i 10 anni dell'Unione monetaria (figura stilizzata con il simbolo €): le 12 stelle dell'anello sono nettamente più grandi del normale.",
    "Numista indica circa 100.000 pezzi.",[S("Numista","https://en.numista.com/5061")],match={"c":"ES","d":"2e","com":True,"text":"monetaria"},years=[2009],side="O")
err("l1000-1997","errore","1000 lire 1997 con la Germania divisa","Sulla mappa dell'Europa la Germania ha ancora il confine interno tra Est e Ovest.",
    "È un errore di disegno, non di conio, e riguarda moltissime monete: da solo non le rende preziose, anche se online si leggono cifre altissime.",
    [S("Valtellina Mobile","https://valtellinamobile.it/valore-1000-lire/"),S("WorldCoinsInfo","https://worldcoinsinfo.com/it/italy-repubblica-monete.html")],t=["itl-1000-europa"],years=[1997],side="R")
err("l200-1978","errore","200 lire 1978 con la mezzaluna","Lato con la testa di donna: una piccola mezzaluna in rilievo appena sotto il collo.",
    "Difetto del conio ricercato dai collezionisti. Le stime che si leggono vanno da circa 90 a 200 euro, solo in fior di conio.",
    [S("Trend Online","https://www.trend-online.com/risparmio/monete-rare-vecchie-200-lire-valore/"),S("GreenMe","https://www.greenme.it/lifestyle/costume-e-societa/vecchie-monete-200-lire-possono-valere-quasi-1000-euro/")],t=["itl-200-lavoro"],years=[1978],side="O")
err("l5-1969","errore","5 lire 1969 con l'1 capovolto","Guarda la prima cifra della data con una lente: l'1 è rovesciato, con la base in alto.",
    "Numista la elenca come variante a parte, con circa 960.000 pezzi.",[S("Numista","https://pl.numista.com/730")],t=["itl-5-delfino"],years=[1969])
err("l500-1957","variante","500 lire 1957 «Prova» con le bandiere controvento","Caravelle: le bandiere sugli alberi puntano verso la poppa. C'è la scritta PROVA e la data 1957 sul bordo.",
    "Non è un errore ma una prova: circa 1.000 pezzi, donati a politici e autorità. Molto falsificata: serve una perizia.",
    [S("Numista","https://en.numista.com/141785"),S("Pandolfini","https://www.pandolfini.it/it/asta-0045/repubblica-italiana-500-lire-prova-1957-201510010101200")],t=["itl-500-caravelle"],years=[1957,1958],side="R")
err("l200-1979","variante","200 lire 1979 «testa pelata»","Lato con la testa di donna: i capelli sulla parte alta della testa sono quasi lisci, senza dettagli.",
    "Nota tra i collezionisti. Non ho trovato una fonte solida: confrontala con un esperto prima di darle un valore.",[],t=["itl-200-lavoro"],years=[1979],side="O")
err("l5-1989","errore","5 lire 1989 con il timone rovesciato","Gira la moneta sull'asse orizzontale: un lato resta a testa in giù, mentre nelle altre annate torna dritto.",
    "Nota tra i collezionisti come errore di orientamento dei coni. Non ho trovato una fonte solida.",[],t=["itl-5-delfino"],years=[1989],rule="axis")
err("chf-5f-bordo","normale","5 franchi 1985-1993 con la scritta del bordo incisa","La scritta sul bordo è incavata invece che in rilievo.",
    "È normale: in quegli anni la Zecca federale usò la scritta incavata, poi nel 1994 tornò a quella in rilievo.",[S("Swissmint","https://www.swissmint.ch/dam/it/sd-web/uF2jYPYeBoNC/Pr%C3%A4geliste-2026.pdf")],t=["chf-5f-5"],years=list(range(1985,1994)))
err("chf-asse","normale","Franchi fino al 1981 con il retro capovolto","Girando la moneta come una pagina, il retro appare a testa in giù.",
    "È normale: da 50 centesimi a 5 franchi il retro era capovolto fino al 1981. Dal 1982 i due lati sono dritti: un retro capovolto dal 1982 in poi è invece un'anomalia da far vedere.",
    [S("Banca nazionale svizzera","https://www.snb.ch/en/services-events/digital-services/faq-overview/qas_muenzen")],t=["chf-50r-3","chf-1f-3","chf-2f-3","chf-5f-5"],years=list(range(1968,1983)))
err("chf-senza-b","normale","Franchi 1970-1985 senza la lettera B","Manca la piccola B di Berna.","È normale: dal 1970 al 1985 le monete non avevano il segno di zecca, tornato nel 1986.",
    [S("Swissmint","https://www.swissmint.ch/dam/it/sd-web/uF2jYPYeBoNC/Pr%C3%A4geliste-2026.pdf")],match={"a":"CHF"},years=list(range(1970,1986)))
err("gr-lettere","normale","Euro greci 2002 con una lettera nella stella","Una F, una E o una S dentro una delle stelle.",
    "Non è un errore: indica che la moneta fu coniata per la Grecia in Francia, Spagna o Finlandia.",[],match={"c":"GR"},years=[2002],side="O")
for id,ti,lo,wh in [
 ("gen-asse","Asse ruotato","I due lati non sono allineati: girando la moneta, il retro resta inclinato. L'app lo misura se scatti le due foto con la procedura guidata.","I due coni non erano allineati. Più la rotazione è vicina a 90° o 180°, più interessa."),
 ("gen-decentrata","Conio decentrato","Il disegno è spostato e il bordo è più largo da un lato. L'app lo misura sulla foto.","Il tondello non era al centro quando è stato colpito. Vale la pena quando manca parte del disegno."),
 ("gen-doppia","Doppia battuta","Scritte o contorni si vedono due volte, leggermente spostati.","La moneta è stata colpita due volte. Non confonderla con l'ombra dovuta alla luce."),
 ("gen-tondello","Tondello sbagliato","Peso, diametro o colore non corrispondono a quelli della scheda. Pesala con una bilancia di precisione.","Disegno coniato sul disco di un'altra moneta, oppure disco difettoso."),
 ("gen-rottura","Rottura o eccesso di metallo","Una linea o una macchia in rilievo che non fa parte del disegno.","Il conio era crepato o scheggiato. Se il segno è incavato è un graffio, non un errore."),
 ("gen-centro","Centro e anello fuori posto","Monete da 1 e 2 euro, 500 e 1000 lire: il disco centrale è spostato, forato o esce dall'anello.","Assemblaggio difettoso del bimetallo.")]:
    err(id,"errore",ti,lo,wh,[])
json.dump({"v":1,"errors":E},open(OUT/"errors.json","w"),ensure_ascii=False,separators=(",",":"))
ids={t["id"] for t in T}
for e in E:
    for x in e.get("t",[]): assert x in ids,(e["id"],x)
from collections import Counter
print(len(T),"tipi",dict(Counter(t["a"] for t in T)),"|",len(E),"voci errori",dict(Counter(e["k"] for e in E)))
