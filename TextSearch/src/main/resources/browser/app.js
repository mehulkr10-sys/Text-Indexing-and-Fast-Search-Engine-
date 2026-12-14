const token = location.hash.slice(1) || sessionStorage.getItem('indexora-token');
if (token) sessionStorage.setItem('indexora-token',token);
history.replaceState(null,'','/');
const statusLine=document.querySelector('#status'), results=document.querySelector('#results');
const searchForm=document.querySelector('form'), searchButton=searchForm.querySelector('button');
const askButton=document.querySelector('#ask'), overview=document.querySelector('#overview');
const themeButton=document.querySelector('#theme');
const systemTheme=window.matchMedia('(prefers-color-scheme: dark)');
let savedTheme=localStorage.getItem('indexora-theme');

function applyTheme(dark) {
    document.documentElement.dataset.theme=dark ? 'dark' : 'light';
    themeButton.setAttribute('aria-pressed',String(dark));
}
applyTheme(savedTheme ? savedTheme==='dark' : systemTheme.matches);
systemTheme.addEventListener('change',event=>{if(!savedTheme) applyTheme(event.matches);});
themeButton.addEventListener('click',()=>{
    const dark=document.documentElement.dataset.theme!=='dark';
    savedTheme=dark?'dark':'light';
    localStorage.setItem('indexora-theme',savedTheme);
    applyTheme(dark);
});
let previousQuestion='';
let viewRequest=0;
async function request(path, options={}) {
    const response=await fetch(path,{...options,headers:{'X-Indexora-Token':token}});
    if(response.status===403) throw new Error('Open the local browser interface again from the desktop app.');
    if(!response.ok) throw new Error(await response.text());
    return response;
}
searchForm.onsubmit=async event=>{
    event.preventDefault();
    const version=++viewRequest;
    searchButton.disabled=true;
    statusLine.textContent='Searching your library…';
    overview.replaceChildren();
    try {
        const data=await (await request('/search?'+encodeURIComponent(document.querySelector('#query').value))).json();
        if(version!==viewRequest) return;
        results.replaceChildren();
        statusLine.textContent=data.total ? data.total.toLocaleString()+' '+(data.total===1?'match':'matches')+' · '+data.ms.toFixed(1)+' ms'
            : 'No matching documents. Try different terms or import documents in the desktop app.';
        for(const hit of data.hits){
            const article=document.createElement('article'), title=document.createElement('h2');
            const meta=document.createElement('div'), button=document.createElement('button'), snippet=document.createElement('p');
            article.className='result';
            meta.className='result-meta';
            meta.textContent='Local document';
            title.textContent=hit.title;
            button.textContent='Read preview';
            button.setAttribute('aria-expanded','false');
            snippet.textContent=hit.snippet;
            button.onclick=async()=>{
                if(button.getAttribute('aria-expanded')==='true'){
                    snippet.textContent=hit.snippet; button.textContent='Read preview'; button.setAttribute('aria-expanded','false');
                    return;
                }
                button.disabled=true;
                try {
                    snippet.textContent=await (await request('/preview?'+hit.id)).text();
                    button.textContent='Close preview'; button.setAttribute('aria-expanded','true');
                } catch(error){statusLine.textContent=error.message;}
                finally {button.disabled=false;}
            };
            article.append(meta,title,snippet,button); results.append(article);
        }
    } catch(error){if(version===viewRequest) statusLine.textContent=error.message;}
    finally {searchButton.disabled=false;}
};
askButton.onclick=async()=>{
    const input=document.querySelector('#query').value.trim();
    if(!input) { statusLine.textContent='Enter a question first.'; return; }
    const version=viewRequest;
    askButton.disabled=true;
    overview.textContent='Generating with local Ollama…';
    try {
        const data=await (await request('/ask',{method:'POST',body:JSON.stringify({question:input,previous:previousQuestion})})).json();
        if(version!==viewRequest) return;
        previousQuestion=input.slice(0,300);
        const heading=document.createElement('h2'); heading.textContent='AI overview';
        const answer=document.createElement('pre'); answer.textContent=data.answer;
        const sources=document.createElement('div'); sources.className='sources';
        overview.replaceChildren(heading,answer,sources);
        for(const source of data.sources){
            const button=document.createElement('button'); button.className='source'; button.textContent=source.name;
            button.onclick=async()=>{
                try { const preview=document.createElement('pre');
                    preview.textContent=await (await request('/preview?'+source.id)).text(); overview.append(preview); }
                catch(error){statusLine.textContent=error.message;}
            };
            sources.append(button);
        }
    } catch(error){if(version===viewRequest) overview.textContent=error.message;}
    finally {askButton.disabled=false;}
};
document.querySelector('#analytics').onclick=async()=>{
    const version=++viewRequest;
    overview.replaceChildren();
    statusLine.textContent='Loading library analytics…';
    try{
        const data=await (await request('/analytics')).json();
        if(version!==viewRequest) return;
        const cards=document.createElement('div'); cards.className='metrics';
        const databaseSize=new Intl.NumberFormat(undefined,{maximumFractionDigits:1}).format(data.bytes/1048576)+' MB';
        const metrics=[['Recorded searches',data.searches], ['SQLite storage',databaseSize],
            ...Object.entries(data.types).map(([type,count])=>[type+' documents',count])];
        for(const [label,value] of metrics){
            const card=document.createElement('article'), number=document.createElement('strong'), caption=document.createElement('span');
            card.className='metric'; number.textContent=value; caption.textContent=label;
            card.append(number,caption); cards.append(card);
        }
        results.replaceChildren(cards);
        statusLine.textContent='Library analytics';
    }catch(error){if(version===viewRequest) statusLine.textContent=error.message;}
};
