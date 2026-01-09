const WebSocket = require('ws');
const wss = new WebSocket.Server({ port: 3000 });

// map of client id -> ws
const clients = new Map();

wss.on('connection', function connection(ws) {
  ws.on('message', function incoming(message) {
    try {
      const msg = JSON.parse(message);
      switch (msg.type) {
        case 'join':
          if (msg.id) {
            clients.set(msg.id, ws);
            ws._id = msg.id;
            ws.send(JSON.stringify({ type: 'joined', id: msg.id }));
            console.log('joined', msg.id);
          }
          break;
        case 'call':
          // caller initiates a call request to 'to'
          if (msg.to) {
            const target = clients.get(msg.to);
            if (target) {
              // forward call request, include from
              msg.from = ws._id || null;
              target.send(JSON.stringify(msg));
              console.log(`call from ${ws._id} to ${msg.to}`);
            } else {
              // target not connected
              ws.send(JSON.stringify({ type: 'error', message: 'target_not_available', to: msg.to }));
              console.log(`call failed: target ${msg.to} not available`);
            }
          }
          break;
        case 'accept':
        case 'reject':
          // forward accept/reject back to caller
          if (msg.to) {
            const target = clients.get(msg.to);
            if (target) {
              msg.from = ws._id || null;
              target.send(JSON.stringify(msg));
              console.log(`${msg.type} from ${ws._id} to ${msg.to}`);
            } else {
              ws.send(JSON.stringify({ type: 'error', message: 'target_not_available', to: msg.to }));
            }
          }
          break;
        case 'offer':
        case 'answer':
        case 'ice':
          // forward to recipient
          if (msg.to && clients.has(msg.to)) {
            const target = clients.get(msg.to);
            // include sender id
            msg.from = ws._id || null;
            target.send(JSON.stringify(msg));
            // logging
            // console.log(`${msg.type} forwarded from ${ws._id} to ${msg.to}`);
          } else {
            // If target not found, inform sender
            ws.send(JSON.stringify({ type: 'error', message: 'target_not_available', to: msg.to }));
          }
          break;
        default:
          // ignore unknown types
          ws.send(JSON.stringify({ type: 'error', message: 'unknown_type' }));
          break;
      }
    } catch (e) {
      console.error('invalid message', e);
      try { ws.send(JSON.stringify({ type: 'error', message: 'invalid_json' })); } catch (e2) {}
    }
  });

  ws.on('close', function() {
    if (ws._id) {
      clients.delete(ws._id);
      console.log('left', ws._id);
    }
  });
});

console.log('Signaling server running on ws://localhost:3000');
