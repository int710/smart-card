"""Explicit live demo on the newly reloaded blank JCVM. Checkpoints are in backend/target only."""
from pathlib import Path
import sys
import json, urllib.request, urllib.error, http.cookiejar, uuid, base64, time

ROOT=Path(__file__).resolve().parents[2]
STATE=ROOT/'backend/target/crypto-demo-state.json'
BASE='http://localhost:7816'
cookies=http.cookiejar.CookieJar()
client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))
csrf=''
def call(method,path,body=None,admin=False):
    headers={'Content-Type':'application/json'}
    if admin:headers['X-CSRF-Token']=csrf
    req=urllib.request.Request(BASE+path,None if body is None else json.dumps(body).encode(),headers,method=method)
    try:
        with client.open(req,timeout=90) as response: result=json.load(response)
    except urllib.error.HTTPError as error:
        result=json.load(error)
        raise RuntimeError(path+': '+str(result.get('error','HTTP '+str(error.code)))) from None
    if not result.get('ok'):raise RuntimeError(path+': '+str(result.get('error')))
    return result

properties={}
for line in (ROOT/'backend/application-local.properties').read_text(encoding='utf-8-sig').splitlines():
    if '=' in line and not line.lstrip().startswith('#'):
        key,value=line.split('=',1);properties[key.strip()]=value.strip()
secret=properties.get('locker.admin.password-file',properties.get('locker.admin.password',''))
csrf=call('POST','/api/admin/auth/login',{'password':secret})['csrfToken']
secret=None
state=json.loads(STATE.read_text())
call('POST','/api/reader/connect',{})
status=call('GET','/api/status')
assert status['card']['id']==state['cardId'], 'Wrong physical card; refusing live test'
for remaining in [2,1,0]:
    try:call('POST','/api/pin/verify',{'pin':'0000'})
    except RuntimeError:pass
    else:raise AssertionError('Wrong PIN accepted')
    pin=call('GET','/api/pin/state')['pin']
    assert pin['created'] and pin['tries']==remaining
row=next(c for c in call('GET','/api/admin/virtual-cards',admin=True)['cards'] if c['cardId']==state['cardId'])
assert row['pinStatus']=='BLOCKED' and row['rsaFingerprint'] and row['cryptoProtocol']==4
print('PASS: 3 wrong PINs block actual chip; admin shows BLOCKED and RSA/AES protocol4',flush=True)
result=call('POST','/api/admin/virtual-cards/'+state['cardId']+'/action',{'action':'reset-pin'},True)['result']
call('POST','/api/reader/connect',{})
call('POST','/api/pin/create',{'otp':result['activationOtp'],'pin':state['pin']})
call('POST','/api/pin/verify',{'pin':state['pin']})
image=base64.b64encode((ROOT/'backend/target/crypto-avatar.jpg').read_bytes()).decode()
assert call('GET','/api/profile')['profile']['anh']==image
assert call('GET','/api/wallet/balance')['balance']==97500
row=next(c for c in call('GET','/api/admin/virtual-cards',admin=True)['cards'] if c['cardId']==state['cardId'])
assert row['pinStatus']=='READY'
print('PASS: final backend RSA-before-PIN, reset preserves image/balance; admin READY',flush=True)
call('POST','/api/pin/logout',{})
call('POST','/api/admin/auth/logout',{},True)
print('Demo remains active, PIN2468, balance97500; PIN session closed',flush=True)
