// Build the README artwork from local sources. Chrome renders the canvas layout offline.
import { execFileSync } from 'node:child_process'
import { mkdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const out = resolve(here, '../images')
const tmp = resolve(here, '../../build/readme')
mkdirSync(tmp, { recursive: true })
mkdirSync(out, { recursive: true })
const chrome = process.env.CHROME || (process.platform === 'win32'
    ? resolve(process.env.ProgramFiles || 'C:/Program Files','Google/Chrome/Application/chrome.exe')
    : process.platform === 'darwin' ? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' : 'google-chrome')
const art = readFileSync(resolve(here,'layout.js'),'utf8')
const icon = readFileSync(resolve(here,'../../app/src/main/res/drawable/orbit.xml'),'utf8')
const paths = [...icon.matchAll(/android:pathData="([^"]+)"/g)].map(m => m[1])
if (paths.length !== 3) throw Error('Expected the three MaskGO launcher paths')
for (const theme of ['light','dark']) {
    const names = ['home','rules','audit','apps','coarse','detail']
    const assets = names.map(name => {
        const file = resolve(here,'screens',name+'-'+theme+'.png')
        if (process.argv.includes('--banner-only')) return ''
        if (!existsSync(file)) throw Error('Missing screenshot: '+file)
        return '<img id="'+name+'" src="data:image/png;base64,'+readFileSync(file).toString('base64')+'">'
    }).join('')
    const file = resolve(tmp, theme+'.html')
    writeFileSync(file, '<!doctype html><html lang="zh-CN"><meta charset="utf-8"><body>'+assets+
        '<script>const theme="'+theme+'",iconPaths='+JSON.stringify(paths)+';\n'+art+'</script></body></html>')
    const html = execFileSync(chrome, ['--headless=new', '--disable-background-networking', '--disable-gpu',
        '--no-default-browser-check','--no-first-run','--user-data-dir='+resolve(tmp,'profile'),
        '--dump-dom',pathToFileURL(file).href], {encoding:'utf8',maxBuffer:32*1024*1024,timeout:60000,windowsHide:true,stdio:['ignore','pipe','pipe']})
    const matches = [...html.matchAll(/<output id="([a-z-]+)">data:image\/webp;base64,([^<]+)<\/output>/g)]
    if (matches.length !== (process.argv.includes('--banner-only') ? 2 : 6)) throw Error('Incomplete layout: '+html.slice(-360))
    for(const [,key,data] of matches) {
        const dest = resolve(out,key+'-'+theme+'.webp')
        writeFileSync(dest,Buffer.from(data,'base64'))
        console.log(key,theme)
    }
}
