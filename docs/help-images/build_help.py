#!/usr/bin/env python3
"""Regenerates the in-app help guide images (help_q1..q4) for every app language.

    python3 docs/help-images/build_help.py

Inputs:  screens/home_<lang>.png and screens/threads_<lang>.png — full 1080x2400 emulator
         screenshots of the Home and Threads tabs in each language (en, hi, id, pt).
         Recapture them when those screens change:
           adb shell cmd locale set-app-locales com.instaget.downloader --locales hi
Output:  app/src/main/res/drawable[-hi|-in|-pt]-nodpi/help_q{1..4}.png
Needs:   Pillow and Google Chrome (rendered headless). Working files go to docs/help-images/out/.

To add a language: add its texts to T, its screenshots to screens/, and a row to OUT.
"""
import os, subprocess
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
WORK = os.path.join(HERE, "out"); os.makedirs(WORK, exist_ok=True)
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
CROP = (0, 132, 1080, 880)   # toolbar through the download button, below the status bar
OUT = {"en": "drawable-nodpi", "hi": "drawable-hi-nodpi", "in": "drawable-in-nodpi", "pt": "drawable-pt-nodpi"}
from PIL import Image, ImageChops
T={
'en':dict(share='Share',copy='Copy link',story='Add to<br>story',msg='Messages',mail='Mail',more='More',files='Files',sharing='Sharing link',
  s1='Tap on the Share button under a post.',c2='Tap “Copy link”.',c3='Paste the link here and tap “Download”.',h2='Tap “Share”.',
  sel='Select “InstGet”. If you do not see the app icon here, scroll to the side or tap on “More” apps.',s4='Download will start promptly in the InstGet app.',
  m2='Tap “More”',note='and you will get the option to copy the link.',t3='Paste the copied link in the InstGet app.'),
'hi':dict(share='शेयर करें',copy='लिंक कॉपी करें',story='स्टोरी में<br>जोड़ें',msg='मैसेज',mail='मेल',more='ज़्यादा',files='फ़ाइलें',sharing='लिंक शेयर करें',
  s1='पोस्ट के नीचे शेयर बटन पर टैप करें।',c2='“लिंक कॉपी करें” पर टैप करें।',c3='लिंक यहाँ पेस्ट करें और “डाउनलोड करें” पर टैप करें।',h2='“शेयर करें” पर टैप करें।',
  sel='“InstGet” चुनें। अगर ऐप का आइकन यहाँ न दिखे, तो साइड में स्क्रॉल करें या “ज़्यादा” पर टैप करें।',s4='InstGet ऐप में डाउनलोड तुरंत शुरू हो जाएगा।',
  m2='“ज़्यादा” पर टैप करें',note='और आपको लिंक कॉपी करने का विकल्प मिलेगा।',t3='कॉपी किया हुआ लिंक InstGet ऐप में पेस्ट करें।'),
'in':dict(share='Bagikan',copy='Salin tautan',story='Tambahkan<br>ke cerita',msg='Pesan',mail='Email',more='Lainnya',files='File',sharing='Bagikan tautan',
  s1='Ketuk tombol Bagikan di bawah postingan.',c2='Ketuk “Salin tautan”.',c3='Tempel tautan di sini lalu ketuk “Unduh”.',h2='Ketuk “Bagikan”.',
  sel='Pilih “InstGet”. Jika ikon aplikasi tidak terlihat di sini, geser ke samping atau ketuk “Lainnya”.',s4='Unduhan akan langsung dimulai di aplikasi InstGet.',
  m2='Ketuk “Lainnya”',note='dan Anda akan mendapat opsi untuk menyalin tautan.',t3='Tempel tautan yang disalin di aplikasi InstGet.'),
'pt':dict(share='Compartilhar',copy='Copiar link',story='Adicionar<br>ao story',msg='Mensagens',mail='E-mail',more='Mais',files='Arquivos',sharing='Compartilhar link',
  s1='Toque no botão Compartilhar abaixo de um post.',c2='Toque em “Copiar link”.',c3='Cole o link aqui e toque em “Baixar”.',h2='Toque em “Compartilhar”.',
  sel='Selecione “InstGet”. Se o ícone do app não aparecer aqui, deslize para o lado ou toque em “Mais”.',s4='O download começará em seguida no app InstGet.',
  m2='Toque em “Mais”',note='e você verá a opção de copiar o link.',t3='Cole o link copiado no app InstGet.'),
}
ic=lambda d,extra='':f'<svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="#222" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" {extra}>{d}</svg>'
heart=ic('<path d="M12 20s-7-4.4-7-9.5A4 4 0 0 1 12 8a4 4 0 0 1 7 2.5C19 15.6 12 20 12 20z"/>')
comment=ic('<path d="M20 11.5a8 8 0 0 1-11.8 7L4 20l1.4-4.1A8 8 0 1 1 20 11.5z"/>')
repost=ic('<path d="M7 7h9l-2.5-2.5M17 17H8l2.5 2.5M16 7v5M8 17v-5"/>')
send=ic('<path d="M21 4L3 10.5l7 2.5 2.5 7L21 4zM10 13l4-4"/>')
share=ic('<circle cx="6" cy="12" r="2.2"/><circle cx="17" cy="6" r="2.2"/><circle cx="17" cy="18" r="2.2"/><path d="M8 11l7-4M8 13l7 4"/>')
link=ic('<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>')
plus=ic('<circle cx="12" cy="12" r="8" stroke-dasharray="3 2.4"/><path d="M12 9v6M9 12h6"/>')
more=ic('<path d="M12 15V4M8 8l4-4 4 4M5 13v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5"/>')
chat=ic('<path d="M20 11.5a8 8 0 0 1-11.8 7L4 20l1.4-4.1A8 8 0 1 1 20 11.5z"/>','style="stroke:#fff"')
mail=ic('<rect x="3.5" y="6" width="17" height="12" rx="2"/><path d="M4 7.5l8 6 8-6"/>','style="stroke:#fff"')
folder=ic('<path d="M3.5 7.5a2 2 0 0 1 2-2h4l2 2.5h7a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"/>','style="stroke:#fff"')
copy=ic('<rect x="8" y="8" width="11" height="12" rx="2"/><path d="M5 16V6a2 2 0 0 1 2-2h8"/>')
def actions(counts):
    cells=[(heart,counts[0]),(comment,counts[1]),(repost,counts[2])]
    h=''.join(f'<span class="act">{i}<b>{c}</b></span>' for i,c in cells)
    return f'<div class="actions">{h}<span class="act hl">{send}<b>{counts[3]}</b></span></div>'
def circ(icon,label,hl=False,bg='#f0f0f2'):
    return f'<div class="cell{" hl" if hl else ""}"><div class="circ" style="background:{bg}">{icon}</div><span>{label}</span></div>'
def app(inner,label,hl=False):
    return f'<div class="cell app{" hl" if hl else ""}">{inner}<span>{label}</span></div>'
def step(n,t,body=''): return f'<div class="step"><div class="t"><i>{n}.</i><span>{t}</span></div>{body}</div>'
post='<div class="post"></div>'
css='''*{box-sizing:border-box}body{margin:0;background:#fff;font-family:-apple-system,Helvetica,Arial,sans-serif;color:#111;width:680px;padding:14px 18px 22px}
.step{margin-bottom:26px}.t{display:flex;font-size:23px;line-height:1.35;margin-bottom:12px}.t i{font-style:normal;width:40px;flex:none}
.step>*:not(.t){margin-left:40px}
.post{height:150px;border-radius:4px;background:linear-gradient(120deg,#6a3df5,#8f3bf0 55%,#c531d6)}
.actions{display:flex;gap:22px;align-items:center;padding:12px 8px}.act{display:flex;align-items:center;gap:6px;font-size:18px;padding:5px 7px}.act b{font-weight:500}
.hl{outline:3px solid #e8412f;outline-offset:2px}
.row{display:flex;gap:14px;align-items:flex-start;padding:8px 4px}
.cell{display:flex;flex-direction:column;align-items:center;gap:7px;width:96px;font-size:14px;text-align:center;padding:8px 2px;line-height:1.25}
.circ{width:62px;height:62px;border-radius:50%;display:flex;align-items:center;justify-content:center}
.tray{background:linear-gradient(#efe6fb,#f6f3fa);border-radius:6px;padding:10px 6px}
.app{width:112px;font-size:16px}.app img,.sq{width:74px;height:74px;border-radius:50%}.sq{display:flex;align-items:center;justify-content:center}.sq svg{width:36px;height:36px}
.shot{width:560px;border:1px solid #ddd;border-radius:6px;display:block}
.note{font-size:20px;margin:14px 0 10px 40px}
.linksheet{background:#e9e9ec;border-radius:22px 22px 0 0;padding:20px 24px 26px;width:520px}.linksheet h4{margin:0 0 14px;font-size:21px}
.lk{background:#f6f6f8;border-radius:14px;padding:14px 18px;display:flex;justify-content:space-between;align-items:center;color:#777;font-size:16px}'''
for L,t in T.items():
    src='id' if L=='in' else L
    Image.open(f'{HERE}/screens/home_{src}.png').crop(CROP).save(f'{WORK}/app_home_{L}.png')
    Image.open(f'{HERE}/screens/threads_{src}.png').crop(CROP).save(f'{WORK}/app_threads_{L}.png')
    sheet_ig=lambda which: '<div class="row">'+circ(share,t['share'],which=='share')+circ(link,t['copy'],which=='copy')+circ(plus,t['story'])+circ(chat,t['msg'],bg='#34b56a')+circ(mail,t['mail'],bg='#4a7dff')+'</div>'
    sheet_th='<div class="row">'+circ(more,t['more'],True)+circ(chat,t['msg'],bg='#34b56a')+circ(plus,t['story'])+circ(mail,t['mail'],bg='#4a7dff')+'</div>'
    apps='<div class="tray"><div class="row">'+app('<img src="../../store-screenshots/icon_512.png">','InstGet',True)+app(f'<div class="sq" style="background:#34b56a">{chat}</div>',t['msg'])+app(f'<div class="sq" style="background:#4a7dff">{mail}</div>',t['mail'])+app(f'<div class="sq" style="background:#f2a93b">{folder}</div>',t['files'])+'</div></div>'
    ig=post+actions(['6,228','1,144','210','277']); th=actions(['1.2K','151','45','19'])
    pages={
    'help_q1': step(1,t['s1'],ig)+step(2,t['c2'],sheet_ig('copy'))+step(3,t['c3'],f'<img class="shot" src="app_home_{L}.png">'),
    'help_q2': step(1,t['s1'],ig)+step(2,t['h2'],sheet_ig('share'))+step(3,t['sel'],apps)+step(4,t['s4']),
    'help_q3': step(1,t['s1'],th)+step(2,t['m2'],sheet_th+f'<p class="note">{t["note"]}</p><div class="linksheet"><h4>{t["sharing"]}</h4><div class="lk"><span>https://www.threads.com<br>/@username/post/…</span>'+copy+'</div></div>')+step(3,t['t3'],f'<img class="shot" src="app_threads_{L}.png">'),
    'help_q4': step(1,t['s1'],th)+step(2,t['m2'],sheet_th)+step(3,t['sel'],apps)+step(4,t['s4']),
    }
    for k,v in pages.items():
        html, raw = f'{WORK}/{k}_{L}.html', f'{WORK}/{k}_{L}.raw.png'
        open(html,'w',encoding='utf-8').write(f'<!doctype html><html lang="{src}"><meta charset="utf-8"><style>{css}</style><body>{v}</body>')
        subprocess.run([CHROME,'--headless=new','--disable-gpu','--hide-scrollbars','--force-device-scale-factor=2',
                        '--window-size=680,1700',f'--screenshot={raw}',f'file://{html}'],check=True,capture_output=True)
        im=Image.open(raw).convert('RGB')
        bottom=ImageChops.difference(im,Image.new('RGB',im.size,'white')).getbbox()[3]
        dest=os.path.join(REPO,'app/src/main/res',OUT[L]); os.makedirs(dest,exist_ok=True)
        im.crop((0,0,im.width,min(im.height,bottom+30))).save(f'{dest}/{k}.png',optimize=True)
    print(L,'done')
