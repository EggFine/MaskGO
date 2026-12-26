// A 1280-unit artboard at 2x density, following the GO family of README banners.
const dark = theme === 'dark'
const ink = dark ? '#effffc' : '#092933'
const muted = dark ? '#afd5cf' : '#385e64'
const font = '"Noto Sans SC","Microsoft YaHei",system-ui,sans-serif'
const rgba = (hex, a) => hex + Math.round(255*a).toString(16).padStart(2,'0')
const stops = (g, colors) => {
    colors.forEach((v,i) => g.addColorStop(i/(colors.length-1),v))
    return g
}
function box(c,x,y,w,h,r,fill) {
    c.beginPath()
    c.roundRect(x,y,w,h,r)
    c.fillStyle=fill
    c.fill()
}
function text(c,t,x,y,size,weight,color,align='left') {
    c.fillStyle=color
    c.font=weight+' '+size+'px '+font
    c.textAlign=align
    c.fillText(t,x,y)
}
function board(h,hero) {
    const canvas=document.createElement('canvas')
    canvas.width=2560
    canvas.height=h*2
    const c=canvas.getContext('2d')
    c.scale(2,2)
    c.imageSmoothingQuality='high'
    box(c,0,0,1280,h,28,stops(c.createLinearGradient(0,0,1280,h),
        dark ? ['#061214','#072328','#083137'] : ['#eff8f8','#ddf1ef','#cbe9eb']))
    c.clip()
    const light=(x,y,r,hex,alpha) => {
        c.fillStyle=stops(c.createRadialGradient(x,y,0,x,y,r), [rgba(hex,alpha),rgba(hex,0)])
        c.fillRect(0,0,1280,h)
    }
    light(1090,h*.6,540,dark?'#0b988e':'#65cfc0',hero ? .36 : .16)
    light(784,h*.05,440,dark?'#10597c':'#ffffff',.48)
    // Wide glass arcs echo the orbital path without placing detail behind the type.
    c.save()
    c.translate(1180,h*.14)
    c.rotate(-.46)
    for(const rad of [1390,1170,960,744,580,401,258]) {
        c.save()
        c.translate(-100+rad*.44,35+rad*.12)
        c.scale(1.17,.90)
        const g=c.createRadialGradient(0,0,rad*.65,0,0,rad)
        const bright=dark?'#49eee0':'#ffffff'
        const steel=dark?'#010c19':'#167c88'
        const a=hero ? .25 : .15
        g.addColorStop(0,rgba(bright,0))
        g.addColorStop(.43,rgba(bright,a*.18))
        g.addColorStop(.72,rgba(steel,a*.26))
        g.addColorStop(.80,rgba(steel,a*.57))
        g.addColorStop(.84,rgba(bright,a*1.13))
        g.addColorStop(.88,rgba(bright,a*.50))
        g.addColorStop(1,rgba(bright,0))
        c.fillStyle=g
        c.fillRect(-rad,-rad,rad*2,rad*2)
        c.restore()
    }
    c.restore()
    const base=dark?'#071316':'#eaf5f6'
    c.fillStyle=stops(c.createLinearGradient(0,0,965,30),[rgba(base,.97),rgba(base,.82),rgba(base,.39),rgba(base,0)])
    c.fillRect(0,0,1280,h)
    return c
}
function logo(c) {
    c.save()
    c.translate(86,78)
    box(c,0,0,100,100,24,'#072c36')
    c.strokeStyle=dark?'#40717c':'#0f4756'
    c.lineWidth=1.1
    c.stroke()
    c.translate(50,50)
    c.scale(1.37,1.37)
    c.translate(-54,-54)
    c.lineWidth=4.2
    c.lineCap='round'
    c.strokeStyle='#80ecd1'
    c.stroke(new Path2D(iconPaths[0]))
    c.fillStyle='#f5fffb'
    c.fill(new Path2D(iconPaths[1]),'evenodd')
    c.fillStyle='#ffbc69'
    c.fill(new Path2D(iconPaths[2]))
    c.restore()
}
function orb(c) {
    c.save()
    c.translate(987,212)
    const gradient=(x1,y1,x2,y2,colors)=>stops(c.createLinearGradient(x1,y1,x2,y2),colors)
    const glass = (p,width,palette,soften=1) => {
        c.save()
        c.lineCap='round'
        c.lineJoin='round'
        c.shadowBlur=dark?46:59
        c.shadowColor=dark?'#2de9ce91':'#07546688'
        c.shadowOffsetX=dark?0:10
        c.shadowOffsetY=dark?0:22
        c.strokeStyle=gradient(-122,-137,118,111,palette)
        c.lineWidth=width
        c.stroke(p)
        c.shadowColor='transparent'
        c.globalAlpha=.69*soften
        c.strokeStyle=gradient(118,-127,-94,142,['#ffffff','#a6f2f7','#ffffff','#0ba396','#ffffff'])
        c.lineWidth=width+1.6
        c.stroke(p)
        c.globalAlpha=1
        c.strokeStyle=gradient(-122,-137,118,111,palette)
        c.lineWidth=width-1
        c.stroke(p)
        c.globalAlpha=.38
        c.lineWidth=width*.72
        c.strokeStyle=gradient(-30,-112,100,133,dark?['#008496','#0b3445','#00554e']:['#fbffff','#27b3aa','#c9f4e6'])
        c.stroke(p)
        c.globalAlpha=.82*soften
        c.translate(-1.4,-2.7)
        c.lineWidth=width*.16
        c.strokeStyle=gradient(74,-140,-56,115,['#ffffff','#51dfd100','#86eefa96','#ffffff00','#a7ffff'])
        c.stroke(p)
        c.restore()
    }
    const ring=new Path2D()
    ring.arc(0,0,128,-.51,4.60)
    const sea=dark ? ['#b9fff3','#077fa0','#32ddd4','#008973','#bffff1'] :
        ['#eefefe','#2ea4b2','#8be1da','#0a9c88','#c8fcf2']
    glass(ring,23,sea)
    const orbit = (a,b,top) => {
        const ellipse=new Path2D()
        ellipse.ellipse(0,7,206,46,-.47,a,b)
        glass(ellipse,top?14:11,top?sea:[sea[1],sea[3],sea[2]],top?1:.38)
    }
    orbit(Math.PI,2*Math.PI,false)
    const pin=new Path2D('M0 -88 C-40 -88 -70 -58 -70 -20 C-70 26 -25 70 0 94 C25 70 70 26 70 -20 C70 -58 40 -88 0 -88 Z M28 -22 A28 28 0 1 0 -28 -22 A28 28 0 1 0 28 -22 Z')
    c.save()
    c.shadowBlur=dark?54:55
    c.shadowOffsetY=dark?0:28
    c.shadowColor=dark?'#adeae090':'#27596680'
    c.fillStyle=gradient(-69,-88,48,89,dark ?
        ['#ffffff','#64c6d6','#e9ffff','#a0e9de','#ffffff'] :
        ['#ffffff','#f4ffff','#b6dedf','#ffffff','#c1f0e8'])
    c.fill(pin,'evenodd')
    c.shadowColor='transparent'
    c.strokeStyle='#ffffff'
    c.lineWidth=1.3
    c.stroke(pin)
    c.clip(pin,'evenodd')
    c.beginPath()
    c.ellipse(-58,-86,160,82,-.34,0,Math.PI*2)
    c.fillStyle=gradient(0,-85,0,-8,['#ffffff24','#ffffffbf'])
    c.fill()
    c.lineWidth=11
    c.strokeStyle=gradient(-35,-89,18,90,['#faffffad','#16859344','#ffffffc7','#2abcd244'])
    c.stroke(pin)
    c.restore()
    orbit(0,Math.PI,true)
    c.beginPath()
    c.arc(89,-100,24,0,Math.PI*2)
    c.shadowColor='#ffad44aa'
    c.shadowBlur=42
    c.fillStyle=stops(c.createRadialGradient(82,-112,0,89,-100,27),['#fffde0','#ffcf82','#f89a37','#ffe3ae'])
    c.fill()
    c.lineWidth=1.2
    c.strokeStyle='#fff5da'
    c.stroke()
    c.restore()
}
function banner(zh) {
    const c=board(420,true)
    logo(c)
    text(c,'MaskGO',82,285,84,820,ink)
    text(c,zh?'Android 应用隐私保护与访问审计':'Per-app privacy controls for Android',87,345,27,550,muted)
    orb(c)
    return c.canvas
}
function triptych(names,labels) {
    const c=board(704,false)
    const w=270,h=w*1560/720
    for(let i=0;i<3;i++) {
        const image=document.getElementById(names[i])
        if(image.naturalWidth!==720 || image.naturalHeight!==1560) throw Error('Check '+names[i])
        const mid=248+392*i
        const x=mid-w/2,y=36
        c.save()
        c.shadowColor=dark?'#010810ad':'#1e5a693b'
        c.shadowOffsetY=25
        c.shadowBlur=52
        box(c,x,y,w,h,30,dark?'#081112':'#f1f5f5')
        c.shadowColor='transparent'
        c.clip()
        c.drawImage(image,x,y,w,h)
        c.restore()
        c.beginPath()
        c.roundRect(x,y,w,h,30)
        c.strokeStyle=dark?'#a5eee53d':'#153c4828'
        c.lineWidth=1.25
        c.stroke()
        text(c,labels[i],mid,667,22,700,ink,'center')
    }
    return c.canvas
}
function output(id,canvas) {
    const el=document.createElement('output')
    el.id=id
    el.textContent=canvas.toDataURL('image/webp',.94)
    document.body.appendChild(el)
}
window.onload=()=>{
    output('banner',banner(true))
    output('banner-en',banner(false))
    if(!document.getElementById('home'))return
    const app=['home','rules','audit'], more=['apps','coarse','detail']
    output('app',triptych(app,['地区与位置','替换规则','访问审计']))
    output('more',triptych(more,['独立方案','隐私策略','访问明细']))
    output('app-en',triptych(app,['Region and location','Rules','Access history']))
    output('more-en',triptych(more,['App profiles','Privacy controls','Access details']))
}
