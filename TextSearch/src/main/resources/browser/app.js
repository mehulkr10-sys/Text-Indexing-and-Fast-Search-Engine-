const token = location.hash.slice(1) || sessionStorage.getItem('indexora-token');
if (token) sessionStorage.setItem('indexora-token',token);
history.replaceState(null,'','/');
const statusLine=document.querySelector('#status'), results=document.querySelector('#results');
let previousQuestion='';
async function request(path, options={}) {
    const response=await fetch(path,{...options,headers:{'X-Indexora-Token':token}});
    if(response.status===403) throw new Error('Open the local browser interface again from the desktop app.');
    if(!response.ok) throw new Error(await response.text());
    return response;
}
document.querySelector('form').onsubmit=async event=>{
    event.preventDefault();
    try {
        const data=await (await request('/search?'+encodeURIComponent(document.querySelector('#query').value))).json();
        results.replaceChildren();
        statusLine.textContent=data.total+' matches in '+data.ms.toFixed(1)+' ms';
        for(const hit of data.hits){
            const article=document.createElement('article'), button=document.createElement('button'), snippet=document.createElement('p');
            button.textContent=hit.title; snippet.textContent=hit.snippet;
            button.onclick=async()=>{try{snippet.textContent=await (await request('/preview?'+hit.id)).text();}
                                    catch(error){statusLine.textContent=error.message;}};
            article.append(button,snippet); results.append(article);
        }
    } catch(error){statusLine.textContent=error.message;}
};
document.querySelector('#ask').onclick=async()=>{
    const input=document.querySelector('#query').value.trim(), overview=document.querySelector('#overview');
    if(!input) { statusLine.textContent='Enter a question first.'; return; }
    overview.textContent='Generating with local Ollama…';
    try {
        const data=await (await request('/ask',{method:'POST',body:JSON.stringify({question:input,previous:previousQuestion})})).json();
        previousQuestion=input.slice(0,300);
        const answer=document.createElement('pre'); answer.textContent=data.answer;
        overview.replaceChildren(answer);
        for(const source of data.sources){
            const button=document.createElement('button'); button.textContent=source.name;
            button.onclick=async()=>{
                try { const preview=document.createElement('pre');
                    preview.textContent=await (await request('/preview?'+source.id)).text(); overview.append(preview); }
                catch(error){statusLine.textContent=error.message;}
            };
            overview.append(button);
        }
    } catch(error){overview.textContent=error.message;}
};
document.querySelector('#analytics').onclick=async()=>{
    try{
        const data=await (await request('/analytics')).json();
        results.replaceChildren();statusLine.textContent=data.searches+' recorded searches • '+data.bytes+' database bytes';
        for(const [type,count] of Object.entries(data.types)){
            const row=document.createElement('p');row.textContent=type+' documents: '+count; results.append(row);
        }
    }catch(error){statusLine.textContent=error.message;}
};
