const token = location.hash.slice(1) || sessionStorage.getItem('indexora-token');
if (token) sessionStorage.setItem('indexora-token',token);
history.replaceState(null,'','/');
const statusLine=document.querySelector('#status'), results=document.querySelector('#results');
async function request(path) {
    const response=await fetch(path,{headers:{'X-Indexora-Token':token}});
    if(!response.ok) throw new Error('Open the local browser interface again from the desktop app.');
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
document.querySelector('#analytics').onclick=async()=>{
    try{
        const data=await (await request('/analytics')).json();
        results.replaceChildren();statusLine.textContent=data.searches+' recorded searches • '+data.bytes+' database bytes';
        for(const [type,count] of Object.entries(data.types)){
            const row=document.createElement('p');row.textContent=type+' documents: '+count; results.append(row);
        }
    }catch(error){statusLine.textContent=error.message;}
};
