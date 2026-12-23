"""Dựng ngân hàng câu hỏi, kiểm tra trích dẫn với chính PDF gốc. Python + PyMuPDF."""
from pathlib import Path
from collections import Counter
from hashlib import sha256
import argparse, json, re, shutil, unicodedata
import pymupdf

ROOT=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--source',type=Path,default=ROOT/'tai-lieu',help='Thư mục chứa 14 PDF gốc (mặc định: tai-lieu).')
SOURCE=parser.parse_args().source
MATERIALS=[
 ('lt1','bai1-tongquanthethongminh.pdf','Bài 1 · Tổng quan thẻ thông minh'),
 ('lt2','bai2-gioithieuchungvejavacard.pdf','Bài 2 · Công nghệ Java Card'),
 ('lt3','bai3-gioithieuvengonngujavatrongjavacard.pdf','Bài 3 · Ngôn ngữ Java trong Java Card'),
 ('lt4','bai4-javacardapis.pdf','Bài 4 · Java Card API'),
 ('th1','baithuchanhso1-lamquenvoiapdu.pdf','Thực hành 1 · Cơ chế APDU'),
 ('th2','baithuchanhso2-cacdoituongtrongjavacard.pdf','Thực hành 2 · Đối tượng và bộ nhớ'),
 ('th3','baithuchanhso3-thaotacnguyentovagiaodich.pdf','Thực hành 3 · Nguyên tử và giao dịch'),
 ('th4','baithuchanhso4-phuongthucinstall.pdf','Thực hành 4 · Phương thức install'),
 ('th5','baithuchanhso5-chiasedoituonggiuacacapplet.pdf','Thực hành 5 · Chia sẻ giữa applet'),
 ('th6','baithuchanhso6-matmatrongjavacard.pdf','Thực hành 6 · Lập trình mật mã'),
 ('crypto','baithuchanh6-matmatrongjavacard.pdf','Slide bổ trợ · Mật mã trong Java Card'),
 ('bt2','baitap2.pdf','Bài tập bổ sung · Thực hành 2'),
 ('extended','bt1-apdumorong.pdf','Bổ sung · APDU mở rộng'),
 ('condition','Bài điều kiện Smart Card 2026-2027.pdf','Đề điều kiện Smart Card 2026–2027')]
CHAPTERS=[
 ('lt1','Lý thuyết 01','Tổng quan thẻ thông minh','theory','Thẻ, bộ nhớ và cấu trúc truyền thông.',['Phân loại thẻ','ROM · EEPROM · RAM','C-APDU và R-APDU'],['lt1']),
 ('lt2','Lý thuyết 02','Công nghệ Java Card','theory','Hiểu vị trí của host, applet và JCRE.',['Kiến trúc hệ thống','Converter và interpreter','Quy trình phát triển'],['lt2']),
 ('lt3','Lý thuyết 03','Java trong Java Card','theory','Nắm giới hạn kiểu dữ liệu và cách ép kiểu.',['byte và short','Ép kiểu biểu thức','Mảng và giới hạn nền tảng'],['lt3']),
 ('lt4','Lý thuyết 04','Java Card API','theory','Chọn đúng lớp và phương thức cho từng việc.',['Applet · APDU · AID','ISO7816 và JCSystem','Util và Shareable'],['lt4']),
 ('th1','Thực hành 01','Gửi và nhận APDU','practice','Theo dõi đúng chiều, vùng nhớ và độ dài dữ liệu.',['Header và dữ liệu','Nhận theo từng phần','Gửi phản hồi'],['th1']),
 ('th2','Thực hành 02','Đối tượng và bộ nhớ','practice','Phân biệt nội dung tạm thời và dữ liệu tồn tại qua reset.',['Persistent và transient','Reset và deselect','Chọn bộ nhớ cho PIN, buffer'],['th2','bt2']),
 ('th3','Thực hành 03','Nguyên tử và giao dịch','practice','Biết dữ liệu nào được khôi phục khi abort.',['Tính nguyên tử','begin · commit · abort','Biến cục bộ trong transaction'],['th3']),
 ('th4','Thực hành 04','Cài đặt applet','practice','Đọc khung tham số cài đặt và đăng ký đúng AID.',['install và constructor','Hai cách register','Li · Lc · La'],['th4']),
 ('th5','Thực hành 05','Chia sẻ đối tượng SIO','practice','Hiểu vai trò server/client và phạm vi chia sẻ.',['Giao diện Shareable','lookupAID và lấy SIO','Tham số qua các context'],['th5']),
 ('th6','Thực hành 06','Lập trình mật mã','practice','Ôn chức năng và trình tự sử dụng API trong bài học.',['MessageDigest','Khóa và chữ ký','Cipher và RandomData'],['th6','crypto']),
 ('extended','Bổ sung 01','APDU mở rộng','supplement','Phân biệt dữ liệu dài với kích thước bộ đệm.',['ExtendedLength','getIncomingLength','Con trỏ nhận và gửi'],['extended']),
 ('condition','Bổ sung 02','Đọc hiểu đề điều kiện','supplement','Phân biệt yêu cầu của đề với lựa chọn khi triển khai.',['Nhận và lưu thông tin','P1 và tra cứu SIO','PIN, ký và kiểm tra tại host'],['condition'])]

def norm(s):return unicodedata.normalize('NFC',re.sub(r'\s+',' ',s)).strip()
docs={};public=[]
for ident,filename,title in MATERIALS:
    path=SOURCE/filename
    with pymupdf.open(path) as pdf:pages=[norm(p.get_text()) for p in pdf]
    dest=ROOT/'tai-lieu'/filename;dest.parent.mkdir(exist_ok=True)
    if path.resolve()!=dest.resolve():shutil.copy2(path,dest)
    docs[ident]={'path':path,'pages':pages}
    public.append(dict(id=ident,title=title,file=filename,pages=len(pages),sha256=sha256(path.read_bytes()).hexdigest()))

questions=[];errors=[];chapter='';document=''
def group(ident,source=None):
    global chapter,document
    chapter=ident;document=source or ident

def cite(ident,page,anchor):
    assert 1<=page<=len(docs[ident]['pages'])
    if isinstance(anchor,dict):
        image=f'figures/{ident}-{page}.png'
        with pymupdf.open(docs[ident]['path']) as pdf:
            pdf[page-1].get_pixmap(matrix=pymupdf.Matrix(1.25,1.25)).save(ROOT/image)
        return dict(doc=ident,page=page,kind='figure',excerpt=anchor['note'],image=image)
    text=docs[ident]['pages'][page-1]
    # PDF có chỗ dính chữ. So khớp bỏ khoảng trắng nhưng giữ nguyên dấu và ký tự.
    indices=[i for i,c in enumerate(text) if not c.isspace()]
    compact=''.join(text[i] for i in indices).casefold()
    needle=''.join(norm(anchor).split()).casefold()
    at=compact.find(needle)
    if at<0:
        errors.append((chapter,page,anchor));return dict(doc=ident,page=page,kind='text',excerpt='')
    begin=indices[at];end=indices[at+len(needle)-1]+1
    lo=max(0,begin-130);hi=min(len(text),max(end+160,begin+340))
    excerpt=('…' if lo else '')+text[lo:hi]+('…' if hi<len(text) else '')
    return dict(doc=ident,page=page,kind='text',excerpt=excerpt,anchor=anchor)

def Q(level,page,anchor,prompt,answer,why,*wrong,more=()):
    assert len(wrong)==3
    answers=[dict(text=answer,reason=why)]
    for item in wrong:
        text,reason=item.split('|',1);answers.append(dict(text=text,reason=reason))
    assert len({a['text'] for a in answers})==4
    ident=f'{chapter}-{sum(q["chapter"]==chapter for q in questions)+1:02}'
    refs=[cite(document,page,anchor)]+[cite(*ref) for ref in more]
    questions.append(dict(id=ident,chapter=chapter,level=level,prompt=prompt,options=answers,correct=0,explanation=why,citations=refs))

exec((Path(__file__).with_name('questions.py')).read_text(encoding='utf-8'),globals())
if errors:raise ValueError('TRÍCH DẪN KHÔNG TÌM THẤY: '+json.dumps(errors,ensure_ascii=False))
for c in CHAPTERS:
    items=[q for q in questions if q['chapter']==c[0]]
    assert len(items)==10,(c[0],len(items))
    assert Counter(q['level'] for q in items)=={1:3,2:3,3:4},c[0]
assert len(questions)==120
assert {c['doc'] for q in questions for c in q['citations']}==set(docs)
bank=dict(version='2026-12-24.1',documents=public,chapters=[dict(id=c[0],label=c[1],title=c[2],group=c[3],description=c[4],core=c[5],documents=c[6]) for c in CHAPTERS],questions=questions)
(ROOT/'bank.js').write_text('window.SMARTCARD_BANK = '+json.dumps(bank,ensure_ascii=False,indent=2)+';\n',encoding='utf-8')
(ROOT/'tools/source-audit.json').write_text(json.dumps(dict(questions=len(questions),documents=len(public),pages=sum(d['pages'] for d in public),citations=sum(len(q['citations']) for q in questions),validated=True,counts=dict(Counter(q['chapter'] for q in questions))),ensure_ascii=False,indent=2),encoding='utf-8')
print(f'OK: {len(questions)} câu; {len(public)} PDF; {sum(d["pages"] for d in public)} trang; mọi trích dẫn đã đối chiếu.')
