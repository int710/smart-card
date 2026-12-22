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
if STATE.exists(): state=json.loads(STATE.read_text())
else:
    state={'username':'demo.crypto.'+uuid.uuid4().hex[:8],'password':uuid.uuid4().hex+'!aA','pin':'2468'}
    def checkpoint():STATE.write_text(json.dumps(state,indent=2),encoding='utf-8')
    checkpoint()
def checkpoint():STATE.write_text(json.dumps(state,indent=2),encoding='utf-8')
if 'profileCode' not in state:
    candidates=call('GET','/api/admin/profiles?query=Demo%20AES%20RSA',admin=True)['profiles']
    profile=next((p for p in candidates if p['fullName']=='Demo AES RSA' and not p.get('username')),None)
    if profile is None: profile=call('POST','/api/admin/profiles',{'fullName':'Demo AES RSA','dateOfBirth':'2000-01-01','hometown':'Ha Noi','phone':'0900000000','email':'demo@example.com'},True)['profile']
    state['profileCode']=profile['code'];checkpoint()
profile=call('GET','/api/admin/profiles?query='+state['profileCode'],admin=True)['profiles'][0]
if not profile.get('username'):
    call('POST','/api/admin/profiles/'+state['profileCode']+'/account',{'username':state['username'],'password':state['password']},True)
if '--renew-blank' in sys.argv:
    diagnostic=call('POST','/api/admin/cards/diagnose-reader',{},True)
    assert diagnostic['cardId']=='0000000000000000', 'Renew allowed only on a blank applet'
    for pending in call('GET','/api/admin/virtual-cards',admin=True)['cards']:
        if pending.get('profileCode')==state['profileCode'] and pending['lifecycleStatus']=='PERSONALIZING':
            call('POST','/api/admin/virtual-cards/'+pending['cardId']+'/action',{'action':'revoke'},True)
if 'cardId' not in state:
    card=call('POST','/api/admin/profiles/'+state['profileCode']+'/issue-card',{},True)['card']
    state['cardId']=card['cardId'];state['otp']=card['activationOtp'];checkpoint()
    print('PASS: real JCVM issuance and RSA public key enrollment',flush=True)
call('POST','/api/reader/connect',{})
pin=call('GET','/api/pin/state')['pin']
if not pin['created']:
    start=time.monotonic();call('POST','/api/pin/create',{'otp':state['otp'],'pin':state['pin']})
    print('PASS: activation/PBKDF2 %.3fs'%(time.monotonic()-start),flush=True)
start=time.monotonic();call('POST','/api/pin/verify',{'pin':state['pin']})
print('PASS: PIN/PBKDF2 %.3fs'%(time.monotonic()-start),flush=True)
image=base64.b64encode((ROOT/'backend/target/crypto-avatar.jpg').read_bytes()).decode()
result=call('PUT','/api/profile/photo',{'pin':state['pin'],'anh':image})
assert result['profile']['anh']==image
print('PASS: photo upload/readback on JCVM (%d bytes)'%result['photoBytes'],flush=True)
result=call('PUT','/api/profile',{'pin':state['pin'],'quequan':'Da Nang','phone':'0999999999','email':'updated@example.com'})
assert result['profile']['anh']==image and result['profile']['quequan']=='Da Nang'
print('PASS: encrypted contact update preserves photo',flush=True)
call('POST','/api/pin/change',{'oldPin':state['pin'],'newPin':'567890'})
state['pin']='567890';checkpoint()
call('POST','/api/pin/verify',{'pin':state['pin']})
assert call('GET','/api/profile')['profile']['anh']==image
print('PASS: PIN change preserves encrypted photo',flush=True)
if not state.get('walletTested'):
    assert call('POST','/api/wallet/topup',{'pin':state['pin'],'amount':100000})['balance']==100000
    assert call('POST','/api/wallet/pay',{'pin':state['pin'],'amount':2500})['balance']==97500
    state['walletTested']=True;checkpoint()
    print('PASS: fresh PIN + RSA for topup/payment; balance=97500',flush=True)
call('POST','/api/reader/disconnect',{})
call('POST','/api/reader/connect',{})
call('POST','/api/pin/verify',{'pin':state['pin']})
assert call('GET','/api/profile')['profile']['anh']==image
print('PASS: reconnect verifies pinned RSA and decrypts same photo',flush=True)
result=call('POST','/api/admin/virtual-cards/'+state['cardId']+'/action',{'action':'reset-pin'},True)['result']
state['otp']=result['activationOtp'];checkpoint()
call('POST','/api/reader/connect',{})
call('POST','/api/pin/create',{'otp':state['otp'],'pin':'2468'})
state['pin']='2468';checkpoint()
call('POST','/api/pin/verify',{'pin':state['pin']})
assert call('GET','/api/profile')['profile']['anh']==image
assert call('GET','/api/wallet/balance')['balance']==97500
print('PASS: administrative PIN recovery preserves photo/profile/balance',flush=True)
for action in ['lock','unlock','revoke','restore']:
    call('POST','/api/admin/virtual-cards/'+state['cardId']+'/action',{'action':action},True)
    if action in ['lock','revoke']:
        try:call('POST','/api/reader/connect',{})
        except RuntimeError:pass
        else:raise AssertionError('Blocked card was accepted')
    else:call('POST','/api/reader/connect',{})
print('PASS: lock/unlock/revoke/restore on physical applet',flush=True)
call('POST','/api/pin/logout',{})
call('POST','/api/user/auth/login',{'username':state['username'],'password':state['password']})
print('PASS: separate user account login',flush=True)
print('Demo card: '+state['cardId']+'; PIN: 2468; credentials: backend/target/crypto-demo-state.json',flush=True)
call('POST','/api/admin/auth/logout',{},True)
