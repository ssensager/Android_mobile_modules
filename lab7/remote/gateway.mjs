import https from 'node:https';
import { readFileSync } from 'node:fs';
import { timingSafeEqual } from 'node:crypto';
import { join } from 'node:path';

const read = file => readFileSync(join(process.env.LOCALAPPDATA, 'TempCoach', file));
const token = read('phone-code.txt').toString().trim().replaceAll('-', '');
if (!/^[A-Z2-9]{20}$/.test(token)) throw new Error('Invalid phone code');
const expected = Buffer.from('Bearer ' + token);
let running = false;

const server = https.createServer({
    key: read('server.key'), cert: read('server.pem'), minVersion: 'TLSv1.2',
    requestTimeout: 15000, headersTimeout: 10000, maxHeaderSize: 4096,
}, async (req, res) => {
    const reply = (status, data = {}) => {
        res.writeHead(status, {'Content-Type':'application/json', 'Cache-Control':'no-store', Connection:'close'});
        res.end(JSON.stringify(data));
    };
    if (req.method !== 'POST' || req.url !== '/v1/chat/completions') return reply(404);
    const auth = Buffer.from(req.headers.authorization || '');
    if (auth.length !== expected.length || !timingSafeEqual(auth, expected)) return reply(401);
    if (running) return reply(429);
    if (!req.headers['content-type']?.startsWith('application/json')) return reply(415);
    if (!req.headers['content-length'] || Number(req.headers['content-length']) > 65536) return reply(413);
    let messages;
    try {
        const chunks = [];
        for await (const chunk of req) chunks.push(chunk);
        messages = JSON.parse(Buffer.concat(chunks).toString()).messages;
        if (!Array.isArray(messages) || !messages.length || messages.length > 10) return reply(400);
        messages = messages.map(({role, content}) => {
            if (!['system','assistant','user'].includes(role) || typeof content !== 'string') throw Error();
            return {role, content};
        });
    } catch { return reply(400); }
    if (running) return reply(429);
    running = true;
    try {
        const upstream = await fetch('http://127.0.0.1:8080/v1/chat/completions', {
            method:'POST', headers:{'Content-Type':'application/json'},
            body: JSON.stringify({model:'local', messages, max_tokens:450, temperature:0.35}),
            redirect:'error', signal:AbortSignal.timeout(95000)
        });
        if (!upstream.ok) return reply(502);
        const content = (await upstream.json()).choices[0].message.content;
        reply(200,{choices:[{message:{role:'assistant',content}}]});
    } catch { reply(503); }
    finally { running = false; }
});
server.maxConnections = 32;
server.listen(17443,'127.0.0.1',()=>console.log('HTTPS ready on loopback:17443'));

