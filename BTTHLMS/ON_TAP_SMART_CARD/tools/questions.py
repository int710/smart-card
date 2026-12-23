# Mỗi câu: mức độ, trang PDF, đoạn neo nguồn, câu hỏi, đáp án đúng, giải thích,
# ba phương án nhiễu kèm giải thích. Thứ tự phương án sẽ được trộn khi làm bài.

group('lt1')
Q(1,8,'xửlý dữliệu tại chỗ','Điểm khác biệt nào của thẻ thông minh so với thẻ từ được slide nhấn mạnh?',
 'Có khả năng xử lý dữ liệu tại chỗ.','Slide nêu thẻ thông minh vừa lưu trữ vừa xử lý dữ liệu tại chỗ.',
 'Chỉ lưu hình ảnh in trên mặt thẻ.|Slide nói đến chip và xử lý dữ liệu, không chỉ thông tin in.',
 'Chỉ dùng để ghi biên lai giấy.|Biên lai giấy thuộc bối cảnh lịch sử, không phải khả năng được hỏi.',
 'Luôn phải gửi mọi phép xử lý ra ngoài.|Điều này trái với khả năng xử lý tại chỗ nêu trong slide.')
Q(1,10,'Thẻ chip nhớ Thẻ vi xử lý','Phân loại theo công nghệ chip gồm hai nhóm nào?',
 'Thẻ chip nhớ và thẻ vi xử lý.','Đây là hai nhóm của tiêu chí công nghệ chip ở trang 10.',
 'Thẻ tiếp xúc và không tiếp xúc.|Đây là cách phân loại theo công nghệ đọc dữ liệu.',
 'Thẻ ngân hàng và thẻ sinh viên.|Đây là ví dụ mục đích sử dụng, không phải loại chip.',
 'ROM và RAM.|Đây là các loại bộ nhớ, không phải hai nhóm thẻ.')
Q(1,37,'0x9000','Trong phần APDU, SW=9000 biểu thị điều gì?',
 'Lệnh được thực hiện thành công và trọn vẹn.','Trang 37 giải thích trực tiếp ý nghĩa thành công của 0x9000.',
 'Lệnh không có INS hợp lệ.|Không có INS mong đợi là một nhóm lỗi khác.',
 'Thẻ yêu cầu nhập lại toàn bộ dữ liệu.|9000 được mô tả là thành công, không phải yêu cầu gửi lại.',
 'Độ dài dữ liệu phản hồi là 9000 byte.|SW biểu thị trạng thái; nó không phải độ dài dữ liệu.')
Q(2,16,'sựkết hợp','Thẻ giao diện kép trao đổi dữ liệu bằng cách nào?',
 'Tiếp xúc trực tiếp hoặc qua tín hiệu vô tuyến.','Slide mô tả giao diện kép kết hợp thẻ tiếp xúc và không tiếp xúc.',
 'Chỉ qua tiếp điểm kim loại.|Phương án này bỏ mất phần không tiếp xúc.',
 'Chỉ qua RFID.|Phương án này bỏ mất phần tiếp xúc trực tiếp.',
 'Chỉ bằng việc đọc chữ in.|Đó không phải hai giao diện được tài liệu mô tả.')
Q(2,23,'bảo toàn nội dung','Loại bộ nhớ nào vừa giữ nội dung khi tắt nguồn, vừa sửa được trong quá trình dùng thẻ?',
 'EEPROM.','Trang 23 nêu cả khả năng giữ nội dung khi tắt nguồn và sửa đổi khi sử dụng.',
 'RAM.|Trang 24 nêu RAM mất nội dung khi ngắt nguồn.',
 'ROM chỉ đọc sau sản xuất.|Trang 22 nêu ROM không ghi được sau khi thẻ được sản xuất.',
 'Bộ đệm trên màn hình host.|Đó không phải loại bộ nhớ trong thẻ đang được hỏi.',more=(('lt1',22,'ROM'),('lt1',24,'RAM')))
Q(2,33,'Length command','Trong C-APDU, Lc và Le lần lượt mô tả gì?',
 'Độ dài dữ liệu lệnh và độ dài dữ liệu phản hồi dự kiến.','Bảng phân biệt Length command với Length expected.',
 'Mã lệnh và mã lớp.|INS và CLA mới đảm nhiệm các vai trò này.',
 'Hai byte trạng thái của phản hồi.|Hai byte trạng thái là SW1 và SW2.',
 'Mã ứng dụng và mã nhân viên.|Lc, Le là trường độ dài, không phải định danh.')
Q(3,24,'không được bảo tồn','Cần một vùng làm việc tạm, chấp nhận mất dữ liệu khi rút nguồn. Chọn bộ nhớ nào theo bài?',
 'RAM.','RAM được trình bày là không gian làm việc tạm thời và không giữ nội dung khi mất nguồn.',
 'ROM.|ROM lưu chương trình cố định, không phải vùng làm việc sửa đổi tạm thời.',
 'EEPROM để tự mất dữ liệu khi mất nguồn.|EEPROM giữ dữ liệu khi mất nguồn nên lý do này sai.',
 'Chỉ chọn theo màu tiếp điểm.|Màu tiếp điểm không quyết định tính lưu giữ của bộ nhớ.')
Q(3,35,'SW1 Status word 1','Một phản hồi không có dữ liệu ứng dụng vẫn phải có phần nào?',
 'SW1 và SW2.','Trang 35 đánh dấu phần dữ liệu là tùy chọn và phần trạng thái là bắt buộc.',
 'Lc và Le.|Đây không phải phần bắt buộc của R-APDU.',
 'Tên đầy đủ của applet.|Cấu trúc phản hồi không bắt buộc chứa tên applet.',
 'Một bản sao toàn bộ C-APDU.|Phản hồi không bắt buộc lặp lại lệnh gửi vào.')
Q(3,12,'các ứng dụng bên ngoài không thể','Với thẻ vi xử lý, cách hiểu nào đúng về truy cập dữ liệu từ bên ngoài?',
 'Thẻ kiểm soát việc xử lý và truy cập theo điều kiện.','Slide nêu ứng dụng bên ngoài không trực tiếp truy cập dữ liệu; thẻ kiểm soát theo điều kiện.',
 'Bất kỳ ứng dụng nào cũng đọc thẳng bộ nhớ.|Điều này trái với nội dung về kiểm soát truy cập.',
 'Thẻ không chứa bộ xử lý.|Đó là nhầm lẫn với nhóm chip nhớ.',
 'Chỉ bảo vệ dữ liệu bằng chữ ký in trên nhựa.|Slide nói về xử lý, điều kiện truy cập và hỗ trợ mã hóa của chip.')
Q(3,30,'giao thức cấp ứng dụng','Đang thiết kế thông điệp trao đổi giữa ứng dụng host và thẻ. Khái niệm nào phù hợp?',
 'APDU ở cấp ứng dụng.','Tài liệu định nghĩa APDU là giao thức cấp ứng dụng giữa thẻ và ứng dụng máy chủ.',
 'ROM ở cấp bộ nhớ.|ROM là bộ nhớ, không phải thông điệp trao đổi ứng dụng.',
 'CPU ở cấp xử lý.|CPU là thành phần phần cứng, không phải định dạng thông điệp.',
 'EEPROM ở cấp lưu trữ.|EEPROM không thay thế vai trò của APDU.')

group('lt2')
Q(1,8,'Phần ngoài thẻ','Máy ảo Java Card được bài giảng chia thành hai phần nào?',
 'Converter ngoài thẻ và interpreter trên thẻ.','Trang 8 chỉ rõ bộ chuyển đổi ở ngoài thẻ, trình thông dịch ở trên thẻ.',
 'Hai trình thông dịch đều nằm trên host.|Không đúng với vị trí hai phần được slide nêu.',
 'Chỉ có compiler của Java SE.|Bài giảng phân biệt bộ chuyển đổi với trình thông dịch Java Card.',
 'Một RAM và một EEPROM.|Đây là loại bộ nhớ, không phải hai phần của máy ảo.')
Q(1,10,'bytecode','Nhiệm vụ nào thuộc trình thông dịch Java Card?',
 'Thực hiện bytecode để thực thi applet.','Trang 10 liệt kê thực hiện bytecode và cuối cùng thực thi applet.',
 'In chữ lên thân thẻ nhựa.|Đây không phải nhiệm vụ được liệt kê của interpreter.',
 'Thay thế mọi chip nhớ bằng màn hình.|Không phải nội dung kiến trúc trong bài.',
 'Chỉ tạo file Word từ source Java.|Đây không phải chức năng interpreter.')
Q(1,17,'ba tính năng','Nhóm nào đúng với ba tính năng bổ sung của JCRE trong slide?',
 'Đối tượng liên tục/tạm thời; nguyên tử/giao dịch; firewall/chia sẻ.','Trang 17 liệt kê đúng ba nhóm này.',
 'Luồng; finalize; mảng nhiều chiều.|Đây không phải danh sách tính năng ở trang 17.',
 'Soạn thảo; in ấn; trình chiếu.|Đây không phải các tính năng thực thi Java Card.',
 'P1; P2; Lc.|Đó là các trường APDU, không phải ba nhóm tính năng.')
Q(2,6,{'note':'Sơ đồ đặt Host Application ở Reader-Side; các Applet ở Card-side, trao đổi C-APDU và R-APDU.'},'Theo sơ đồ, Host Application và Applet nằm ở đâu?',
 'Host ở phía đầu đọc; applet ở phía thẻ.','Hai phía được ghi rõ Reader-Side và Card-side trong hình.',
 'Cả hai bắt buộc là cùng một applet trên thẻ.|Sơ đồ đặt chúng ở hai phía khác nhau.',
 'Host nằm trong chip, applet nằm trong bàn phím.|Đây là đảo sai vị trí hai thành phần.',
 'Applet chính là file export trên máy tính.|File export thuộc quy trình chuyển đổi, không phải vị trí applet trong hình.')
Q(2,9,{'note':'Hình converter nhận class files và export files, xuất CAP file và export file.'},'Theo sơ đồ converter, đầu ra nào có mặt?',
 'CAP file và export file.','Cả hai đầu ra đều được vẽ bên phải converter.',
 'Chỉ source Java chưa biên dịch.|Sơ đồ không mô tả source Java là đầu ra của converter.',
 'Chỉ ảnh màn hình JCIDE.|Không có đầu ra này trong sơ đồ.',
 'Chỉ một lệnh SELECT.|SELECT là lệnh làm việc với applet, không phải đầu ra converter trong hình.')
Q(2,13,{'note':'Trong vùng JCRE có framework classes, installer, system classes, Java Card virtual machine và native methods.'},'Thành phần nào xuất hiện bên trong vùng JCRE của sơ đồ?',
 'Java Card virtual machine và các system classes.','Hình trang 13 đặt các thành phần này trong môi trường JCRE.',
 'Chỉ giao diện nhập liệu của host.|Host không phải nội dung vùng JCRE trong hình.',
 'Trình soạn thảo Word.|Không có thành phần này trong kiến trúc JCRE.',
 'Chỉ phần nhựa và ảnh chủ thẻ.|Phần cứng được vẽ ở tầng bên dưới, không phải toàn bộ JCRE.')
Q(3,12,{'note':'Quy trình trên hình: Java files cùng Java Card API JAR → Java Compiler → Class files → Java Card Converter → CAP.'},'Theo hình quy trình, thứ tự hợp lý để tạo CAP là gì?',
 'Source Java → compiler → class files → converter → CAP.','Chuỗi này đi theo các mũi tên từ phát triển Java đến chuyển đổi Java Card.',
 'Source Java → SELECT → CAP.|SELECT không thực hiện vai trò compiler và converter.',
 'CAP → compiler → source Java.|Đây là đảo ngược chiều quy trình được vẽ.',
 'Class files → host in Console → EEPROM tự có CAP.|Sơ đồ không có bước tự tạo CAP theo cách này.')
Q(3,11,{'note':'Off-card installation program chuyển CAP qua CAD tới on-card installer trong runtime environment của thẻ.'},'Theo sơ đồ cài đặt, chương trình ngoài thẻ gửi dữ liệu qua đâu tới on-card installer?',
 'Qua CAD.','CAD nằm trên đường nối chương trình cài ngoài thẻ tới thẻ thông minh.',
 'Qua một applet Word chạy trên ROM.|Không có thành phần đó trong sơ đồ.',
 'Qua việc đổi tên package Java trên giấy.|Đổi tên không phải đường truyền cài đặt trong hình.',
 'Qua cơ chế kế thừa của class Object.|Kế thừa lớp không thay thế đường kết nối qua CAD.')
Q(3,6,{'note':'Trong hình, C-APDU đi từ Card Acceptance Device sang thẻ; R-APDU đi từ thẻ về Card Acceptance Device.'},'Theo sơ đồ, chiều của C-APDU và R-APDU là gì?',
 'C-APDU đi tới thẻ; R-APDU từ thẻ trở về.','Hai mũi tên thể hiện chiều lệnh và chiều phản hồi tương ứng.',
 'Cả hai chỉ đi từ host sang thẻ.|Điều này bỏ mất mũi tên phản hồi từ thẻ.',
 'R-APDU là source Java gửi vào converter.|R-APDU trong hình nằm ở đường liên lạc với thẻ.',
 'C-APDU chỉ trao đổi giữa hai file export.|Các file export không phải hai phía của đường C-APDU này.')
Q(3,15,'Tuổi thọ của JCRE','Theo slide, tuổi thọ của JCRE tương đương với điều gì?',
 'Vòng đời của thẻ.','Slide ghi JCRE được khởi tạo lúc khởi tạo thẻ và có tuổi thọ tương đương vòng đời thẻ.',
 'Chỉ một lần gọi process.|Đây là phạm vi quá ngắn so với slide.',
 'Chỉ một lần nhập mã nhân viên.|Việc nhập dữ liệu không xác định tuổi thọ JCRE.',
 'Thời gian mở cửa sổ host.|Cửa sổ host không phải vòng đời của JCRE trên thẻ.')

group('lt3')
Q(1,3,'-128','Theo bảng kiểu dữ liệu, byte có độ dài và miền giá trị nào?',
 '8 bit, từ -128 đến 127.','Trang 3 ghi byte là kiểu 8 bit có dấu với miền này.',
 '8 bit, luôn từ 0 đến 255.|Đây không phải miền giá trị byte có dấu của Java trong bảng.',
 '16 bit, từ -32768 đến 32767.|Đây là dòng của short.',
 '32 bit trên mọi nền tảng.|Bảng không mô tả byte như vậy.')
Q(1,3,'short 16 bit','short có độ dài bao nhiêu theo tài liệu?',
 '16 bit.','Bảng trang 3 ghi rõ short dài 16 bit.',
 '1 bit.|Không đúng với dòng short trong bảng.',
 '8 bit.|Đây là độ dài byte trong bảng.',
 'Luôn là một mảng 16 phần tử.|Độ dài kiểu số không phải số phần tử mảng.')
Q(1,10,'mảng một chiều','Tài liệu mô tả Java Card hỗ trợ loại mảng nào?',
 'Mảng một chiều.','Trang 10 nêu chỉ hỗ trợ mảng một chiều.',
 'Chỉ mảng ba chiều.|Trái với mô tả trong slide.',
 'Không có mảng.|Slide có cả ví dụ mảng byte và AID.',
 'Chỉ bảng tính hai chiều.|Đây không phải loại mảng được nêu.')
Q(2,3,'hỗtrợtrên một sốnền tảng','Vì sao không nên mặc định mọi nền tảng trong bài đều hỗ trợ int?',
 'Bảng ghi int chỉ được hỗ trợ trên một số nền tảng.','Mức hỗ trợ int được tài liệu đánh dấu là tùy nền tảng.',
 'Vì byte và int là cùng một kiểu.|Bảng cho độ dài và miền giá trị khác nhau.',
 'Vì mọi phép toán đều trả boolean.|Tài liệu không nói như vậy.',
 'Vì int chỉ dùng để đặt AID.|Không có giới hạn sử dụng như vậy trong bảng.')
Q(2,4,'Các phép tính trung gian','Điểm cần chú ý với phép tính trung gian theo bài giảng là gì?',
 'Kết quả trung gian là int nên cần chú ý ép về byte/short.','Trang 4 nối trực tiếp vấn đề kết quả int với nền tảng không hỗ trợ int.',
 'Kết quả luôn tự đổi thành short trong mọi ngữ cảnh.|Đây không phải khuyến nghị ép kiểu trong bài.',
 'Không bao giờ được phép tính số học.|Các trang sau vẫn đưa ví dụ số học có ép kiểu.',
 'Chỉ cần đổi tên biến sang short.|Tên biến không làm thay đổi kiểu của biểu thức.')
Q(2,11,'Tính kế thừa','Đặc điểm nào được slide khẳng định là vẫn được hỗ trợ như Java?',
 'Tính kế thừa.','Trang 11 nói tính kế thừa được hỗ trợ y như trong Java.',
 'Luồng thread.|Slide ghi Java Card không hỗ trợ luồng.',
 'Mảng nhiều chiều.|Trang 10 giới hạn mảng một chiều.',
 'finalize() như cơ chế bắt buộc.|Slide ghi finalize không được hỗ trợ trong mô tả nền tảng này.')
Q(3,5,'array[(short)(a+1)]','Cần dùng a+1 làm chỉ số mảng, theo ví dụ nào biểu thức đã được ép về short?',
 'array[(short)(a+1)]','Đây là mẫu ép kiểu ngay tại biểu thức chỉ số được trang 5 minh họa.',
 '(short) array[a+1]|Ép kết quả đọc mảng không thể hiện việc ép chính biểu thức chỉ số a+1.',
 'array[a+1] chỉ cần đổi tên array.|Đổi tên mảng không ép kiểu chỉ số.',
 'array["a+1"]|Đây là chuỗi ký tự, không phải biểu thức chỉ số số học của ví dụ.')
Q(3,8,'Là một chỉsốmảng','Trường hợp nào nằm trong danh sách dùng kết quả số học chưa được gán?',
 'Dùng biểu thức làm chỉ số mảng.','Trang 8 liệt kê chỉ số mảng bên cạnh điều kiện if, tham số và switch.',
 'Đặt tên file PDF.|Đó không phải ngữ cảnh biểu thức Java được liệt kê.',
 'In tên người dùng ra màn hình.|Việc in tên không tự nó là một trường hợp số học trong bảng.',
 'Chọn màu giao diện host.|Không phải ngữ cảnh được nêu trong danh sách.')
Q(3,9,'(short)(a*b*c)','Trong ví dụ if, cách nào thể hiện ép kết quả phép nhân về short trước khi so sánh?',
 'if ((short)(a*b*c) < 10)','Trang 9 đưa đúng dạng điều kiện này.',
 'if ("a*b*c" < 10)|Dấu ngoặc kép biến phần biểu thức thành chuỗi.',
 'if ((boolean)(a*b*c) < 10)|Đây không phải phép ép kiểu được ví dụ chỉ ra.',
 'if (a < b < c < 10)|Đây không phải cú pháp so sánh trong ví dụ Java.')
Q(3,10,'Mảng là đối tượng','Từ nhận định mảng là đối tượng trong slide, kết luận nào phù hợp?',
 'Mảng kế thừa các phương thức của Object.','Trang 10 nêu trực tiếp mảng là đối tượng và kế thừa phương thức của Object.',
 'Mảng không thể được truyền vào phương thức Util.|Slide liệt kê các hàm Util làm việc với mảng.',
 'Mảng tự trở thành APDU khi khai báo.|Không có phép chuyển đổi tự động như vậy trong nội dung này.',
 'Mọi mảng đều có nhiều chiều.|Đây là điều trái với giới hạn mảng một chiều.')

group('lt4')
Q(1,10,'javacard.framework','Gói nào cung cấp các lớp khung và giao diện cốt lõi của applet?',
 'javacard.framework','Trang 10 mô tả đây là gói thiết yếu cho chức năng cốt lõi applet.',
 'java.nio.file|Không phải gói framework được trình bày.',
 'javax.swing|Không phải gói khung applet Java Card trong danh sách.',
 'java.awt|Không phải gói cốt lõi được trang này nêu.')
Q(1,14,'mởrộng từlớp Applet','Một lớp applet cần mở rộng lớp nào theo slide?',
 'Applet.','Trang 14 nói applet được tạo phải mở rộng từ lớp Applet.',
 'AID.|AID đóng gói định danh ứng dụng, không phải lớp cơ sở applet.',
 'Util.|Util hỗ trợ thao tác mảng và biến.',
 'ISO7816.|Đây là giao diện chứa các hằng số liên quan chuẩn.')
Q(1,13,'getBuffer()','Phương thức nào trả về mảng byte của bộ đệm APDU?',
 'getBuffer()','Bảng phương thức APDU ở trang 13 mô tả chính xác chức năng này.',
 'setOutgoingLength()|Phương thức đó đặt độ dài dữ liệu phản hồi.',
 'getReason()|Đó là phương thức lấy mã lý do ngoại lệ.',
 'beginTransaction()|Phương thức đó bắt đầu giao dịch.')
Q(2,17,'tiền tốOFFSET_','Các hằng OFFSET_ trong ISO7816 được dùng vào việc gì?',
 'Làm chỉ mục truy cập các trường tiêu đề trong bộ đệm APDU.','Slide phân biệt hằng OFFSET_ với hằng trạng thái SW_.',
 'Chứa lương mặc định của nhân viên.|Không phải ý nghĩa của nhóm hằng tiêu chuẩn.',
 'Thay thế toàn bộ AID.|Offset là vị trí, không phải định danh ứng dụng.',
 'Tạo mảng transient.|Đó là chức năng các hàm makeTransient của JCSystem.')
Q(2,23,'getShort','Muốn ghép hai byte liên tiếp trong mảng thành một short, chọn hàm nào?',
 'Util.getShort(byte[], short)','Trang 23 mô tả getShort nối hai byte từ mảng tại offset được chỉ định.',
 'Util.setShort(byte[], short, short)|setShort làm chiều ngược lại: ghi short thành hai byte.',
 'JCSystem.commitTransaction()|Hàm này hoàn thành giao dịch, không đọc short.',
 'Applet.register()|Hàm này đăng ký applet với JCRE.')
Q(2,20,'makeTransientShortArray','Cần mảng tạm kiểu short, dùng phương thức nào?',
 'JCSystem.makeTransientShortArray','Bảng trang 20 chỉ rõ phương thức tạo mảng tạm short.',
 'JCSystem.makeTransientBooleanArray|Phương thức đó tạo mảng boolean.',
 'Util.arrayCompare|Hàm này so sánh hai vùng mảng, không cấp phát mảng tạm.',
 'APDU.sendBytes|Hàm này gửi dữ liệu, không tạo mảng short.')
Q(3,13,'sendBytesLong','Dữ liệu phản hồi nằm ở mảng riêng outData. Phương thức nào gửi trực tiếp từ mảng đó?',
 'sendBytesLong(outData, offset, length)','Bảng API chỉ rõ sendBytesLong gửi từ mảng outData, còn sendBytes dùng bộ đệm APDU.',
 'sendBytes(offset, length) luôn tự tìm outData.|sendBytes đọc từ bộ đệm APDU, không tự tìm mảng khác.',
 'getBuffer(outData)|getBuffer trong bảng không nhận tham số outData.',
 'setReason(outData)|setReason dùng mã lý do ngoại lệ, không gửi mảng.')
Q(3,15,'public abstract void process','Cần xử lý lệnh APDU đến. JCRE gọi phương thức nào?',
 'process(APDU apdu)','Bảng trang 15 gắn process với xử lý APDU đến.',
 'register() cho mỗi lệnh.|register phục vụ đăng ký thực thể, không thay thế process.',
 'getBytes() trên AID.|Hàm này lấy byte định danh AID.',
 'commitTransaction() cho mọi lệnh.|commit hoàn thành giao dịch, không phải điểm nhận APDU.')
Q(3,21,'Chỉnhững phương thức','Một đối tượng được chia sẻ qua firewall: phần nào được công bố cho bên gọi?',
 'Các phương thức trong giao diện Shareable thích hợp.','Slide giới hạn phương thức khả dụng qua firewall ở giao diện có thể chia sẻ.',
 'Tất cả trường private của đối tượng.|Slide không công bố các trường private qua giao diện.',
 'Tự động mọi phương thức của Object và Applet.|Phạm vi được nói tới là phương thức chỉ định trong giao diện chia sẻ.',
 'Toàn bộ EEPROM của applet.|Shareable không có nghĩa công bố toàn bộ bộ nhớ.')
Q(3,23,'arrayFillNonAtomic','Cần điền giá trị 0 vào một đoạn mảng byte, API nào khớp chức năng?',
 'Util.arrayFillNonAtomic(array, offset, length, (byte) 0)','Bảng mô tả hàm điền một giá trị byte vào đoạn mảng có vị trí và độ dài xác định.',
 'Util.arrayCompare(array, ...)|arrayCompare so sánh, không điền byte.',
 'AID.RIDEquals(...)|RIDEquals so phần RID của AID, không xóa mảng.',
 'APDU.setOutgoing()|Hàm này chuyển hướng truyền, không điền dữ liệu.')

group('th1')
Q(1,1,'getBuffer','Applet lấy mảng bộ đệm APDU qua lời gọi nào?',
 'apdu.getBuffer()','getBuffer trả về mảng byte chứa thông điệp APDU.',
 'apdu.getName()|Tài liệu không đưa ra getName cho việc lấy bộ đệm.',
 'JCSystem.beginTransaction()|Hàm này mở giao dịch, không lấy bộ đệm APDU.',
 'Util.getShort()|Hàm này đọc giá trị short từ hai byte, không lấy bộ đệm.')
Q(1,1,'OFFSET_P1','Muốn đọc tham số P1 trong header, nên truy cập phần tử nào?',
 'buffer[ISO7816.OFFSET_P1]','Hằng OFFSET_P1 chỉ vị trí tham số P1 trong APDU.',
 'buffer[ISO7816.OFFSET_INS]|OFFSET_INS là mã lệnh.',
 'buffer[ISO7816.OFFSET_CLA]|OFFSET_CLA là lớp lệnh.',
 'buffer[ISO7816.OFFSET_P2]|OFFSET_P2 là tham số thứ hai, không phải P1.')
Q(1,2,'setIncomingAndReceive','Lời gọi nào vừa thiết lập chiều nhận vừa nhận phần dữ liệu đầu tiên?',
 'apdu.setIncomingAndReceive()','Tài liệu nêu cả hai tác dụng: thiết lập nhận và đọc phần dữ liệu đầu.',
 'apdu.setOutgoing()|Đây là chiều gửi phản hồi.',
 'apdu.setOutgoingLength(...)|Đây là khai báo độ dài phản hồi.',
 'apdu.sendBytes(...)|Đây là gửi dữ liệu từ thẻ về host.')
Q(2,2,'0xFF','Vì sao ví dụ chuyển byte độ dài thành short bằng phép & 0xFF?',
 'Để diễn giải byte theo giá trị không dấu.','byte của Java có dấu; mặt nạ 0xFF giữ 8 bit để lấy độ dài không âm.',
 'Để nhân độ dài với 255.|Phép AND theo bit không phải phép nhân.',
 'Để tự động cấp thêm 255 byte RAM.|Đây là xử lý giá trị số, không cấp phát bộ nhớ.',
 'Để đổi INS thành CLA.|Phép toán không thay đổi vai trò các trường header.')
Q(2,4,'133','Vì sao không nên giả định một lần nhận sẽ đọc đủ mọi dữ liệu của lệnh?',
 'Có thể nhận từng phần; cần kiểm tra số byte thực nhận và nhận tiếp.','Trang 4 nêu dữ liệu thực nhận có thể ít hơn sức chứa bộ đệm và mô tả việc nhận tiếp.',
 'Mọi APDU luôn chỉ có một byte dữ liệu.|Tài liệu đưa cả ví dụ thông điệp dài.',
 'getBuffer tự tạo một mảng bằng độ dài toàn bộ lệnh.|Bộ đệm APDU có giới hạn riêng, tài liệu nêu tối thiểu 133 byte.',
 'setIncomingAndReceive chỉ trả về SW.|Giá trị trả về là số byte dữ liệu nhận được, không phải SW.')
Q(2,8,'setOutgoingLength','Trình tự gửi phản hồi nào khớp ví dụ?',
 'setOutgoing → setOutgoingLength → sendBytes.','Thiết lập chiều gửi, khai báo độ dài rồi mới truyền dữ liệu.',
 'sendBytes → setOutgoingLength → setOutgoing.|Thứ tự này gửi trước khi thiết lập chiều và độ dài.',
 'setOutgoingLength → beginTransaction → receiveBytes.|Đây không phải chuỗi gửi được minh họa.',
 'receiveBytes → receiveBytes → register.|register đăng ký applet, không gửi phản hồi.')
Q(3,18,'A0','Vận dụng ví dụ máy tính: C-APDU A0 02 02 03 thực hiện phép nhân. Dữ liệu kết quả trước SW là gì?',
 '00 06','INS 02 là nhân; P1=02, P2=03 nên kết quả short là 0006, tiếp theo là 9000.',
 '00 05|0005 là kết quả cộng 2 và 3, không phải nhân.',
 '02 03|Đây là hai toán hạng, không phải kết quả.',
 '90 00|9000 là trạng thái thành công; câu hỏi chỉ hỏi dữ liệu kết quả trước SW.')
Q(3,7,'setOutgoing','Sau khi gọi setOutgoing, có nên tiếp tục đọc phần dữ liệu vào chưa nhận hết không?',
 'Không; tài liệu nói phần dữ liệu vào còn lại bị bỏ khi chuyển chiều.','Vì vậy phải xử lý việc nhận trước khi chuyển sang chiều gửi.',
 'Có, setOutgoing chỉ thay tên mảng.|setOutgoing thiết lập chiều truyền, không đổi tên mảng.',
 'Có, dữ liệu vào tự được sao chép sang EEPROM.|Tài liệu không nêu thao tác lưu tự động đó.',
 'Chỉ cần gọi register để nhận tiếp.|register dùng cho cài đặt applet, không phục hồi dữ liệu vào.')
Q(3,13,'sendBytesLong','Có hai mảng chứa tên và ngày sinh, muốn gửi trực tiếp dữ liệu từ chúng theo ví dụ. Chọn cách nào?',
 'Thiết lập outgoing và tổng độ dài, rồi gọi sendBytesLong cho từng mảng.','Ví dụ truyền từ các mảng riêng qua sendBytesLong sau khi khai báo chiều và tổng độ dài.',
 'Gọi receiveBytes trên từng mảng để gửi.|receiveBytes là nhận, không phải gửi.',
 'Bắt buộc gộp cả hai mảng thành AID.|AID là định danh, không phải vùng ghép phản hồi.',
 'Gọi sendBytesLong trước mọi lệnh setOutgoing.|Ví dụ vẫn thiết lập outgoing và độ dài trước khi gửi.')
Q(3,17,'setShort','Máy tính trong bài có kết quả kiểu short. Vì sao ví dụ dùng Util.setShort và gửi hai byte?',
 'Để mã hóa giá trị short thành hai byte dữ liệu phản hồi.','Ví dụ ghi short vào bộ đệm bằng Util.setShort rồi thiết lập độ dài gửi là 2.',
 'Vì mọi chuỗi ký tự luôn dài hai byte.|Đây là biểu diễn short, không phải quy định độ dài chuỗi.',
 'Để tự tạo SW 9000 trong hai byte kết quả.|Hai byte kết quả là dữ liệu; SW được xét riêng.',
 'Để đổi kết quả thành AID.|Không có thao tác đổi định danh trong ví dụ máy tính.')

group('th2')
Q(1,1,'new','Theo tài liệu, đối tượng được tạo thông thường bằng new thuộc loại nào?',
 'Đối tượng persistent.','Đối tượng thông thường được tạo bằng new là persistent, nội dung tồn tại qua các phiên làm việc.',
 'Luôn CLEAR_ON_DESELECT.|Đó là chính sách của mảng transient được tạo bằng API tương ứng.',
 'Luôn bị hủy khi host in xong.|Không có hành vi tự hủy theo việc in ở host.',
 'Chỉ tồn tại trên host.|Câu hỏi đang xét đối tượng trong applet Java Card.')
Q(1,2,'nội dung','Đặc điểm nào đúng về đối tượng transient theo bài học?',
 'Nội dung được xóa theo sự kiện; bản thân đối tượng và tham chiếu không vì vậy mà biến mất.','Tài liệu phân biệt việc xóa nội dung với sự tồn tại của đối tượng và tham chiếu.',
 'Sau deselect, biến tham chiếu luôn thành null.|Tài liệu nói tham chiếu vẫn được giữ.',
 'Mọi đối tượng transient đều nằm trong ROM.|Nội dung tạm thời được trình bày trong bối cảnh RAM.',
 'Dữ liệu transient luôn tồn tại qua mất nguồn.|Đây là tính chất cần phân biệt với persistent.')
Q(1,2,'false','Sau khi nội dung mảng transient boolean được xóa, giá trị mặc định là gì?',
 'false','Tài liệu nêu giá trị mặc định tương ứng: 0 cho kiểu số, false cho boolean, null cho tham chiếu.',
 'true|true không phải giá trị mặc định được nêu.',
 '9000|9000 là mã trạng thái APDU, không phải boolean.',
 'Một giá trị ngẫu nhiên bắt buộc.|Tài liệu xác định giá trị mặc định, không phải giá trị ngẫu nhiên.')
Q(2,4,'CLEAR_ON_RESET','Mảng CLEAR_ON_RESET được xóa nội dung khi nào?',
 'Khi reset thẻ, bao gồm các trường hợp reset được tài liệu mô tả.','Bài phân biệt CLEAR_ON_RESET với CLEAR_ON_DESELECT; reset là sự kiện xóa của loại này.',
 'Chỉ khi máy chủ in dữ liệu.|In trên host không phải sự kiện xóa được nêu.',
 'Chỉ khi gọi commitTransaction.|Commit là giao dịch, không phải sự kiện này.',
 'Sau mỗi phép cộng trên thẻ.|Không có quy tắc đó trong tài liệu.')
Q(2,6,'NOT_A_TRANSIENT_OBJECT','isTransient trả về gì khi đối số là null hoặc một đối tượng persistent?',
 'JCSystem.NOT_A_TRANSIENT_OBJECT','Trang 6 nêu cả trường hợp null và đối tượng không phải transient.',
 'Luôn CLEAR_ON_RESET.|Giá trị đó mô tả mảng transient có sự kiện reset.',
 'Luôn CLEAR_ON_DESELECT.|Giá trị đó mô tả mảng transient có sự kiện deselect.',
 'Một AID mới.|isTransient truy vấn loại đối tượng, không cấp định danh.')
Q(2,4,'CLEAR_ON_DESELECT','Mảng nào phù hợp với dữ liệu cần xóa khi applet bị bỏ chọn?',
 'Mảng transient tạo với CLEAR_ON_DESELECT.','Đây là sự kiện xóa nội dung khi applet bị deselect; bài cũng nêu nội dung được xóa khi reset.',
 'Mảng new byte[] persistent thông thường.|Mảng đó không tự xóa nội dung chỉ vì deselect.',
 'Mảng lưu trong ROM cố định.|Đây không phải cơ chế mảng tạm thời được hỏi.',
 'Chỉ đổi tên biến thành temp.|Tên biến không quyết định chính sách bộ nhớ.')
Q(3,12,'09 01 02','Trong ví dụ: x=09, buffer={01,02}, buffer1 CLEAR_ON_DESELECT={03,04}, buffer2 CLEAR_ON_RESET={05,06}. Sau deselect rồi chọn lại, dữ liệu đọc được là gì?',
 '09 01 02 00 00 05 06','x và buffer persistent được giữ; buffer1 bị xóa; buffer2 chưa gặp reset nên còn dữ liệu.',
 '00 00 00 00 00 00 00|Deselect không xóa dữ liệu persistent hay mảng chỉ xóa khi reset.',
 '09 01 02 03 04 05 06|buffer1 phải bị xóa bởi deselect.',
 '09 01 02 00 00 00 00|Kết quả này thuộc trường hợp reset trong ví dụ.')
Q(3,12,'reset','Với cùng trạng thái trước đó, sau reset thẻ, phần dữ liệu phản hồi trong ví dụ là gì?',
 '09 01 02 00 00 00 00','Hai mảng transient đều bị xóa khi reset; x và mảng persistent vẫn giữ 09,01,02.',
 '09 01 02 00 00 05 06|buffer2 CLEAR_ON_RESET cũng phải bị xóa.',
 '00 00 00 03 04 05 06|Kết quả này đảo ngược tính chất persistent và transient.',
 '09 00 00 03 04 05 06|Mảng persistent không tự xóa vì reset, còn các mảng transient phải xóa.')
Q(3,1,'tồn tại liên tục','Vận dụng bài tập bổ sung: wrongTryCounter phải giữ số lần nhập PIN sai qua các phiên. Nên lưu bộ đếm ở đâu?',
 'Trường persistent.','Bài tập yêu cầu bộ đếm số lần sai; với điều kiện cần giữ qua phiên trong câu hỏi, tính tồn tại của persistent phù hợp.',
 'Mảng CLEAR_ON_DESELECT.|Deselect sẽ xóa nội dung nên không đáp ứng điều kiện giữ qua phiên.',
 'Chỉ trong biến cục bộ của process.|Biến cục bộ không đảm nhiệm lưu bền giữa các lần gọi như trường persistent.',
 'Chỉ in ra host, không lưu trên thẻ.|Cách đó không đáp ứng điều kiện bộ đếm trên applet.',more=(('bt2',1,'wrongTryCounter'),))
Q(3,1,'tồn tại liên tục','Vận dụng bài tập bổ sung: sau khi nhập đúng PIN, wrongTryCounter cần được cập nhật thế nào?',
 'Gán về 0 theo yêu cầu bài tập.','Bài tập bổ sung quy định tăng bộ đếm khi sai và reset về 0 khi đúng; persistent chỉ quyết định khả năng lưu, không thay quy tắc nghiệp vụ.',
 'Luôn cộng thêm 1 kể cả khi đúng.|Yêu cầu chỉ tăng khi sai và đặt lại khi đúng.',
 'Giữ nguyên mọi lần nhập đúng.|Trái yêu cầu reset bộ đếm khi đúng.',
 'Đổi AID của applet.|Đổi định danh không phải thao tác bộ đếm trong đề.',more=(('bt2',1,'wrongTryCounter'),))

group('th3')
Q(1,1,'nguyên tử','Một thao tác cập nhật persistent có tính nguyên tử có nghĩa gì?',
 'Hoàn tất toàn bộ thao tác hoặc không cập nhật phần nào của thao tác đó.','Bài dùng tình huống gián đoạn để giải thích tính tất cả hoặc không của thao tác nguyên tử.',
 'Luôn cập nhật đúng nửa dữ liệu.|Cập nhật dở dang trái với tính nguyên tử.',
 'Chỉ được dùng số nguyên tố.|Tên gọi không nói về số nguyên tố toán học.',
 'Luôn xóa applet khi có lỗi.|Tài liệu nói về tính nhất quán dữ liệu, không phải xóa applet.')
Q(1,2,'giao dịch','Khi cần cập nhật đồng thời nhiều dữ liệu persistent liên quan, cơ chế nào được bài giới thiệu?',
 'Giao dịch (transaction).','Giao dịch nhóm nhiều cập nhật persistent để đảm bảo cùng hoàn tất hoặc cùng được phục hồi khi hủy.',
 'Đổi tên các biến giống nhau.|Tên biến không tạo giao dịch.',
 'Chỉ gửi thêm Le.|Le là độ dài phản hồi mong đợi, không nhóm cập nhật.',
 'Gọi getBuffer nhiều lần.|Lấy bộ đệm APDU không tạo tính nguyên tử cho nhóm cập nhật.')
Q(1,3,'abortTransaction','API nào chủ động hủy giao dịch?',
 'JCSystem.abortTransaction()','abortTransaction hủy giao dịch; các cập nhật persistent thuộc giao dịch được khôi phục.',
 'JCSystem.commitTransaction()|commitTransaction xác nhận các cập nhật.',
 'JCSystem.beginTransaction()|beginTransaction bắt đầu giao dịch.',
 'apdu.setOutgoing()|Đây là thiết lập chiều truyền APDU.')
Q(2,3,'commitTransaction','Chuỗi nào thể hiện hoàn tất thành công một giao dịch?',
 'beginTransaction → cập nhật persistent → commitTransaction.','Bắt đầu, thực hiện các thay đổi rồi xác nhận là trình tự giao dịch được minh họa.',
 'commitTransaction → cập nhật → beginTransaction.|Đây là thứ tự ngược với vòng đời giao dịch.',
 'setOutgoing → receiveBytes → register.|Đây không phải các bước giao dịch.',
 'abortTransaction → cập nhật → commitTransaction mà không begin.|Không tương ứng trình tự giao dịch trong bài.')
Q(2,6,'tạm thời','Loại dữ liệu nào không được phục hồi giá trị cũ chỉ bởi abortTransaction?',
 'Biến cục bộ và nội dung đối tượng transient.','Bài nêu giao dịch chỉ áp dụng cho đối tượng persistent; biến cục bộ và transient không được undo như persistent.',
 'Mọi trường persistent đã ghi trong giao dịch.|Đây chính là nhóm được cơ chế giao dịch khôi phục khi abort.',
 'Chỉ riêng phần tử đầu của mảng persistent.|Không có ngoại lệ chỉ cho phần tử đầu trong mô tả.',
 'Chỉ dữ liệu có giá trị bằng 0.|Phạm vi phụ thuộc loại dữ liệu, không phụ thuộc giá trị 0.')
Q(2,7,'RAM','Theo phần giải thích ví dụ, biến cục bộ được lưu ở đâu?',
 'Trong vùng ngăn xếp của Java Card ở RAM.','Bài giải thích biến cục bộ ở stack/RAM nên việc abort không phục hồi nó như trường persistent.',
 'Luôn trong ROM.|ROM không phải vùng biến cục bộ được mô tả.',
 'Trong AID của package.|AID là định danh, không phải vùng biến cục bộ.',
 'Chỉ ở máy host.|Biến cục bộ của applet đang được thực thi trên thẻ.')
Q(3,6,'06 07 08 09','Ví dụ hủy cập nhật các vị trí 0–5, rồi giao dịch mới cập nhật và commit vị trí 6–9. Dữ liệu persistent cuối là gì?',
 '00 00 00 00 00 00 06 07 08 09','Nhóm đầu bị abort nên về giá trị cũ 0; nhóm sau được commit nên giữ 06,07,08,09.',
 '00 01 02 03 04 05 06 07 08 09|Nhóm đầu đã bị abort nên không giữ các giá trị 1–5.',
 '00 00 00 00 00 00 00 00 00 00|Nhóm sau đã commit nên không bị hủy.',
 '06 07 08 09 00 00 00 00 00 00|Các cập nhật sau thuộc vị trí 6–9, không chuyển về đầu mảng.')
Q(3,8,'02 04 06','Ví dụ gán persistent={1,2,3}, transient={2,4,6}, biến cục bộ=1 rồi abort. Với persistent ban đầu toàn 0, phần dữ liệu trả về là gì?',
 '00 00 00 02 04 06 01','Persistent được khôi phục về 0; transient và biến cục bộ giữ giá trị đã gán. Trang 8 cho đúng chuỗi này trước 9000.',
 '00 00 00 00 00 00 00|Abort không undo transient và biến cục bộ.',
 '01 02 03 02 04 06 01|Nhóm persistent đã bị abort nên phải trở về 0.',
 '01 02 03 00 00 00 00|Cách này đảo phạm vi tác động của giao dịch.')
Q(3,2,'giao dịch','Vận dụng: số dư và bộ đếm persistent phải cùng thay đổi hoặc cùng giữ nguyên. Cách tổ chức nào phù hợp?',
 'Đặt cả hai cập nhật trong cùng giao dịch rồi commit khi hoàn tất.','Đây là áp dụng mục đích nhóm các thao tác persistent liên quan thành một giao dịch.',
 'Commit số dư trước, sau đó mới bắt đầu giao dịch cho bộ đếm.|Hai lần xác nhận riêng không đảm bảo cùng hoàn tất như điều kiện câu hỏi.',
 'Chuyển cả hai thành biến cục bộ để lưu qua reset.|Biến cục bộ không đáp ứng lưu persistent qua reset.',
 'Chỉ đổi thứ tự hai lệnh gán mà không dùng giao dịch.|Thứ tự gán không tự tạo tính nguyên tử cho cả nhóm.')
Q(3,6,'tạm thời','Trong giao dịch có ghi mảng transient rồi abort; muốn nội dung mảng đó về 0 ngay, phải hiểu thế nào?',
 'Không trông chờ abort xóa mảng; cần xử lý nội dung tạm thời riêng.','Theo phạm vi của giao dịch trong bài, transient không được undo; yêu cầu xóa ngay phải được xử lý riêng.',
 'Abort luôn tự điền 0 mọi mảng transient.|Trái với kết quả minh họa trong bài.',
 'Chỉ cần đặt tên mảng là persistent.|Tên biến không thay đổi loại bộ nhớ.',
 'Commit lần nữa chắc chắn xóa mảng transient.|Commit không phải thao tác xóa mảng transient.')

group('th4')
Q(1,1,'install','Ai gọi phương thức install để tạo một applet instance theo bài học?',
 'JCRE trong quá trình cài đặt.','Phần mở đầu mô tả JCRE gọi install, từ đó applet được khởi tạo và đăng ký.',
 'Mỗi lần người dùng nhập một ký tự trên host.|Nhập ký tự không đồng nghĩa cài đặt applet.',
 'Mọi phương thức Util.|Util không có vai trò tự cài đặt applet.',
 'Chính PDF tài liệu.|PDF là tài liệu mô tả, không phải thành phần thực thi.')
Q(1,3,'register()','register() không tham số dùng AID nào theo tài liệu?',
 'AID mặc định được chỉ ra trong CAP.','Bài phân biệt register() dùng AID mặc định với register(byte[],short,byte) chỉ định AID.',
 'Chuỗi bất kỳ vừa in ra host.|Việc in chuỗi không đặt AID.',
 'Luôn là mã sinh viên.|Đó có thể là dữ liệu ứng dụng, không phải mặc định của API.',
 'Luôn là 9000.|9000 là SW thành công, không phải AID mặc định.')
Q(1,3,'register','Muốn chỉ định AID từ một đoạn mảng byte khi đăng ký instance, dùng dạng nào?',
 'register(byte[] bArray, short bOffset, byte bLength).','Dạng có tham số chỉ rõ vùng byte chứa AID để đăng ký.',
 'getBuffer()|Hàm này lấy bộ đệm APDU.',
 'commitTransaction()|Hàm này xác nhận giao dịch.',
 'sendBytesLong(...)|Hàm này gửi dữ liệu phản hồi.')
Q(2,2,'khởi tạo','Tại sao tài liệu khuyên cấp phát các đối tượng cần thiết trong phần khởi tạo khi cài đặt?',
 'Để chuẩn bị tài nguyên và tránh thiếu bộ nhớ trong quá trình hoạt động.','Phần khởi tạo được dùng cấp phát tài nguyên; tài liệu lưu ý lỗi thiếu bộ nhớ nếu cấp phát lúc đang chạy.',
 'Để bắt buộc thay AID ở mỗi APDU.|Cấp phát tài nguyên không yêu cầu thay AID mỗi lệnh.',
 'Để host không còn phải gửi APDU.|Applet vẫn trao đổi bằng APDU sau cài đặt.',
 'Để mọi dữ liệu thành ROM.|Khởi tạo không có nghĩa biến mọi dữ liệu thành ROM.')
Q(2,3,'bOffset','Trong install(byte[] bArray, short bOffset, byte bLength), bOffset có ý nghĩa gì?',
 'Vị trí bắt đầu dữ liệu tham số trong bArray.','Bài mô tả bArray chứa tham số, bOffset là điểm bắt đầu, bLength là độ dài.',
 'Luôn là mã INS.|INS thuộc APDU khi xử lý lệnh, không phải ý nghĩa tham số này.',
 'Số lần PIN sai tối đa.|Tham số không quy định chính sách PIN.',
 'Giá trị tiền lương.|Đây không phải trường nghiệp vụ của ví dụ lương.')
Q(2,4,'Li','Trong khung tham số cài đặt, Li, Lc, La lần lượt mô tả độ dài của những phần nào?',
 'AID instance, thông tin điều khiển, dữ liệu applet.','Sơ đồ phân chia ba phần biến độ dài theo thứ tự Li, Lc, La.',
 'CLA, INS và SW.|Đó là các khái niệm APDU khác, không phải ba phần cài đặt này.',
 'Tên, tuổi và lương.|Đây không phải khung tham số cài đặt được mô tả.',
 'ROM, RAM và EEPROM.|Ba loại bộ nhớ không phải ý nghĩa Li,Lc,La.')
Q(3,4,'bOffset','Vận dụng sơ đồ: bOffset=0, Li=9, Lc=2. Byte độ dài La nằm tại chỉ số nào?',
 '13','La ở bOffset+Li+Lc+2 = 0+9+2+2=13; dữ liệu applet bắt đầu ở chỉ số 14.',
 '12|Chỉ số 12 vẫn thuộc phần thông tin điều khiển trong khung này.',
 '14|14 là vị trí bắt đầu dữ liệu applet sau byte La.',
 '9|Chỉ số 9 nằm trong các byte AID, chưa tới La.')
Q(3,4,'La','AID instance có độ dài 0 nhưng dữ liệu applet có độ dài khác 0: có thể xem hai thông tin này là một không?',
 'Không; Li và La là hai trường độ dài riêng trong khung.','Sơ đồ có các vùng độc lập cho AID và dữ liệu ứng dụng, nên không thể suy La từ riêng Li.',
 'Có, Li=0 luôn buộc La=0.|Sơ đồ không quy định ràng buộc đồng nhất hai độ dài đó.',
 'Có, mọi byte dữ liệu applet đều là AID.|Hai vùng có chức năng khác nhau.',
 'Có, La luôn bằng SW1.|La là độ dài dữ liệu cài đặt, không phải trạng thái phản hồi.')
Q(3,9,'53 56 30 31 09','Trong ví dụ DIEM_THI, sau cài đặt và chọn applet, phản hồi minh họa chứa những gì?',
 'ID sinh viên mặc định SV01 và số môn học 09, rồi SW 9000.','Trang ví dụ hiển thị dữ liệu 53 56 30 31 09 tương ứng SV01 và 09 trước trạng thái thành công.',
 'Chỉ AID DIEM_THI, không có dữ liệu.|Ví dụ đọc dữ liệu ID và số môn, không chỉ trả AID.',
 'Tên và lương của nhân viên.|Đó là ngữ cảnh bài tập khác.',
 'Mỗi lần chọn applet sẽ xóa hết điểm.|Trang này không nêu hành vi xóa dữ liệu khi chọn.')
Q(3,10,'môn','Theo bài tập cuối tài liệu install, cấu trúc một cặp mã môn–điểm và ràng buộc cập nhật nào đúng?',
 'Mã môn 1 byte, điểm 1 byte; mã môn duy nhất và in lại sau thao tác thay đổi.','Đề yêu cầu quản lý cặp mã môn–điểm, không trùng mã và in thông tin sau thêm/sửa/xóa.',
 'Mã môn luôn là chuỗi 80 byte; được trùng tùy ý.|Không khớp kích thước và điều kiện duy nhất của đề.',
 'Chỉ được thêm, không được sửa hay xóa.|Đề có cả sửa và xóa.',
 'Điểm phải là một AID package.|Điểm là dữ liệu của môn, không phải định danh package.')

group('th5')
Q(1,1,'Shareable','Để định nghĩa giao diện chia sẻ, giao diện ứng dụng phải kế thừa gì?',
 'javacard.framework.Shareable.','Shareable là giao diện đánh dấu; giao diện chia sẻ kế thừa trực tiếp hoặc gián tiếp từ nó.',
 'APDU.|APDU là lớp trao đổi thông điệp, không phải giao diện đánh dấu SIO.',
 'Util.|Util cung cấp các tiện ích mảng, không thay Shareable.',
 'Scanner.|Scanner thuộc host Java thông thường, không phải cơ chế chia sẻ trong bài.')
Q(1,2,'máy chủ','Vai trò server và client trong cơ chế SIO được hiểu thế nào?',
 'Server cung cấp đối tượng chia sẻ; client sử dụng dịch vụ qua giao diện.','Vai trò ở đây dựa trên cung cấp hay sử dụng dịch vụ chia sẻ giữa applet.',
 'Server nhất thiết là máy chủ Internet, client là thẻ.|Trong bài, cả server và client đều có thể là applet trên thẻ.',
 'Server chỉ in màn hình, client chỉ lưu PDF.|Đây không phải vai trò được mô tả.',
 'Client sở hữu toàn bộ bộ nhớ của server.|Chia sẻ bị giới hạn theo giao diện, không chuyển quyền toàn bộ bộ nhớ.')
Q(1,1,'phương thức','Applet ở context khác được truy cập phần nào của đối tượng SIO?',
 'Các phương thức được công bố qua giao diện chia sẻ.','Tài liệu giới hạn quyền truy cập theo các phương thức của giao diện chia sẻ.',
 'Tất cả các trường private.|Shareable không mở các trường private cho client.',
 'Mọi byte trong RAM của server.|Cơ chế không chia sẻ toàn bộ RAM.',
 'Tự động mọi phương thức không khai báo trong giao diện.|Phạm vi được cho phép không bao gồm tùy ý mọi phương thức.')
Q(2,5,'lookupAID','lookupAID trả về gì nếu không tìm thấy AID applet server đã đăng ký?',
 'null','Ví dụ kiểm tra kết quả lookupAID vì server có thể chưa được cài đặt.',
 'Tự tạo và cài applet server.|lookupAID tra cứu, không tự cài đặt.',
 'Một PIN mới.|Tra cứu AID không tạo PIN.',
 'Luôn trả về đối tượng server đầy đủ.|Kết quả là đối tượng AID hoặc null, chưa phải dịch vụ SIO.')
Q(2,6,'clientAID','Server nhận được hai đối số nào trong getShareableInterfaceObject?',
 'AID của client và byte parameter.','JCRE gọi phương thức ở server với clientAID và tham số do client gửi, để server có thể quyết định việc chia sẻ.',
 'Tên host và mật khẩu Windows.|Đó không phải hai đối số của API trong bài.',
 'Toàn bộ khóa bí mật của client.|Cơ chế này không yêu cầu truyền khóa bí mật như vậy.',
 'Chỉ SW1 và SW2.|SW là trạng thái APDU, không phải cặp đối số này.')
Q(2,8,'Shareable','Sau khi lấy được Shareable từ server, client làm gì để gọi dịch vụ đã định nghĩa?',
 'Ép kiểu sang giao diện chia sẻ tương ứng rồi gọi phương thức của giao diện.','Ví dụ client ép kiểu tham chiếu Shareable về giao diện ứng dụng để sử dụng dịch vụ.',
 'Ép kiểu tùy ý sang bất cứ lớp private nào.|Ép kiểu không vượt qua phạm vi giao diện và firewall.',
 'Đổi nó thành chuỗi AID rồi gọi process trực tiếp.|Đó không phải trình tự gọi dịch vụ trong ví dụ.',
 'Xóa applet server rồi gọi phương thức.|Không còn đối tượng cung cấp dịch vụ nếu xóa nó.')
Q(3,11,'6F00','Vì sao ví dụ client truyền một mảng new byte[5] của mình sang server để server ghi có thể lỗi firewall?',
 'Mảng thông thường vẫn thuộc context của client; truyền tham chiếu không tự cấp quyền truy cập.','Ví dụ lỗi 6F00 minh họa hạn chế mảng thông thường; bài đối chiếu với mảng APDU toàn cục.',
 'Vì mọi mảng đúng 5 byte đều bị cấm.|Vấn đề là quyền truy cập context, không phải số 5.',
 'Vì chỉ cần implements Shareable là mọi mảng đều dùng được.|Shareable không tự biến các đối số thành đối tượng được chia sẻ.',
 'Vì SW 9000 luôn có nghĩa lỗi firewall.|Ví dụ lỗi là 6F00, không phải 9000.')
Q(3,10,'getArray','Trong ví dụ server điền dữ liệu vào bộ đệm APDU do client chuyển sang, vì sao cách này khác mảng new byte[] của client?',
 'Bộ đệm APDU là mảng toàn cục được cơ chế truy cập cho phép.','Bài dùng buffer APDU làm ví dụ trao đổi dữ liệu qua context và liệt kê global arrays trong nhóm được phép.',
 'Vì tên biến buf là từ khóa bỏ qua firewall.|Tên biến không quyết định quyền truy cập.',
 'Vì mọi mảng đều tự trở thành global khi làm tham số.|Đây chính là điều ví dụ mảng riêng bị lỗi bác bỏ.',
 'Vì buffer APDU thực chất nằm trên Internet.|Bộ đệm APDU đang được applet truy cập trên thẻ.',more=(('th5',12,'Mảng toàn cục'),))
Q(3,6,'null','Server không ghi đè getShareableInterfaceObject của Applet. Điều gì được tài liệu cảnh báo?',
 'Cài đặt mặc định trả null, nên không tự nhận được dịch vụ chia sẻ mong muốn.','Muốn chia sẻ, server cần ghi đè và trả đối tượng giao diện phù hợp theo điều kiện của mình.',
 'Mặc định chia sẻ tất cả phương thức private.|Tài liệu nói mặc định trả null, không mở toàn bộ đối tượng.',
 'JCRE sẽ tự viết giao diện cho server.|JCRE không tự sinh logic dịch vụ ứng dụng.',
 'Client tự động trở thành server mới.|Không có quy tắc đảo vai trò như vậy.')
Q(3,9,'process','Client đã có SIO của server. Có được gọi trực tiếp mọi phương thức process/select của server qua SIO không?',
 'Không; client chỉ thấy các phương thức trong giao diện chia sẻ.','Ví dụ nhấn mạnh client không tự truy cập các phương thức khác như process và select của server.',
 'Có, SIO cho phép gọi mọi phương thức.|Trái giới hạn giao diện được mô tả.',
 'Có, miễn đổi tên server thành client.|Tên lớp không thay quyền truy cập.',
 'Chỉ cần nối thêm SW 9000 vào tên phương thức.|SW không phải một cách mở rộng giao diện.')

group('th6')
Q(1,1,'MessageDigest','API nào được tài liệu thực hành dùng để tính giá trị băm?',
 'MessageDigest.','Bài bắt đầu phần hàm băm bằng MessageDigest và getInstance.',
 'Scanner.|Scanner dùng nhập liệu host, không phải API băm trong bài.',
 'AID.|AID là định danh ứng dụng.',
 'OwnerPIN.check như một hàm băm tổng quát.|Đây không phải API tính băm tổng quát được trình bày.')
Q(1,7,'toàn vẹn','Hai tính chất mà phần chữ ký số trong bài nhấn mạnh là gì?',
 'Tính xác thực và tính toàn vẹn.','Phần chữ ký số trình bày vai trò xác thực và đảm bảo tính toàn vẹn của dữ liệu.',
 'Nén ảnh và phát video.|Đây không phải chức năng chữ ký được trình bày.',
 'Tăng bộ nhớ và đổi AID.|Chữ ký không cấp thêm bộ nhớ hay đổi định danh.',
 'Thay mọi giao dịch bằng RAM.|Đây không phải vai trò của chữ ký số.')
Q(1,14,'javacardx.crypto','Lớp Cipher được tài liệu chỉ ra nằm trong package nào?',
 'javacardx.crypto.','Phần mã hóa/giải mã giới thiệu lớp Cipher thuộc javacardx.crypto.',
 'java.util.|Đây là package Java thông thường, không phải vị trí lớp Cipher đang học.',
 'javax.smartcardio.|Package này phục vụ trao đổi thẻ từ host Java.',
 'javacard.framework.ISO7816.|Đây là giao diện hằng số APDU, không phải package chứa Cipher.')
Q(2,8,'genKeyPair','Sự khác nhau nào giữa tạo đối tượng khóa và genKeyPair được bài nêu?',
 'Đối tượng khóa mới chưa có giá trị khóa; genKeyPair sinh cặp khóa.','Bài phân biệt cấp đối tượng khóa với bước sinh giá trị cặp khóa bằng KeyPair.genKeyPair.',
 'buildKey luôn tự sinh mọi cặp khóa đã hoàn chỉnh.|Tài liệu nêu khóa được tạo chưa được khởi tạo giá trị.',
 'genKeyPair chỉ gửi SW.|Đây là phương thức sinh cặp khóa, không gửi trạng thái APDU.',
 'Cả hai chỉ đổi tên biến.|Đây là thao tác với đối tượng và giá trị khóa, không phải đổi tên.')
Q(2,9,'MODE_SIGN','Theo ví dụ chữ ký RSA, cặp vai trò khóa nào đúng?',
 'Khóa bí mật dùng ký; khóa công khai dùng kiểm tra chữ ký.','Ví dụ khởi tạo chế độ SIGN với khóa bí mật và VERIFY với khóa công khai.',
 'Chỉ cần AID thay cho cả hai khóa.|AID là định danh, không thay khóa chữ ký.',
 'Luôn dùng PIN làm chữ ký mà không cần khóa.|Ví dụ RSA dùng cặp khóa, PIN không thay chữ ký.',
 'Khóa công khai phải giấu trên thẻ để ký; khóa bí mật gửi cho mọi host.|Cách này đảo ngược vai trò trong ví dụ.',more=(('th6',13,'MODE_VERIFY'),))
Q(2,2,'doFinal','Dữ liệu băm có nhiều phần. Cách dùng update và doFinal nào đúng theo bài?',
 'update cho các phần trung gian; doFinal xử lý phần cuối và hoàn tất.','Phần mô tả API tách cập nhật trung gian với kết thúc tính băm; doFinal còn đưa đối tượng về trạng thái khởi tạo.',
 'doFinal trước rồi mới update các phần đầu.|Đây là thứ tự ngược với quá trình được mô tả.',
 'Chỉ đổi tên mảng thành digest là có giá trị băm.|Cần thực hiện API, không phải đổi tên biến.',
 'update tự in kết quả lên màn hình host.|update xử lý trạng thái băm, không tự in ra host.')
Q(3,2,'doFinal','Dữ liệu cần băm nằm gọn trong một mảng. Theo bài, có bắt buộc gọi update trước doFinal không?',
 'Không; có thể gọi doFinal trực tiếp với toàn bộ dữ liệu.','Phần giải thích nói nếu dữ liệu nằm trong một mảng thì dùng doFinal, update cần khi chia nhiều phần.',
 'Có; phải gọi update đúng 100 lần.|Tài liệu không có quy định số lần cố định đó.',
 'Có; doFinal không được nhận dữ liệu vào.|Chữ ký phương thức doFinal có vùng dữ liệu vào.',
 'Không cần gọi cả update lẫn doFinal.|Muốn có kết quả vẫn phải thực hiện bước tính băm phù hợp.')
Q(3,11,'1024','Theo ví dụ RSA 1024 bit, biến sigLen = 1024/8 có giá trị bao nhiêu byte?',
 '128 byte.','Ví dụ chia số bit cho 8 để có độ dài tính bằng byte: 1024/8=128. Đây là phép đổi đơn vị trong ví dụ, không phải khuyến nghị chọn khóa hiện nay.',
 '1024 byte.|Đã nhầm bit với byte.',
 '8 byte.|8 là số bit trong một byte, không phải kết quả phép chia.',
 '16 byte.|16 là 128/8, không phải 1024/8.')
group('th6','crypto')
Q(3,2,'SHA','Theo slide bổ trợ, SHA-1 cho đầu ra 160 bit. Cần bao nhiêu byte để chứa đầu ra đó?',
 '20 byte.','Slide ghi SHA-1 là 160 bit, tương ứng 20 byte; câu hỏi chỉ kiểm tra kích thước đầu ra trong tài liệu.',
 '160 byte.|160 là số bit, cần chia 8 để ra byte.',
 '32 byte.|32 byte tương ứng 256 bit, không phải 160 bit.',
 'Độ dài luôn bằng dữ liệu vào.|Slide mô tả đầu ra băm có độ dài cố định.',more=())
group('th6')
Q(3,21,'generateData','Trong ví dụ RandomData.generateData tạo 10 byte, nên dựa vào điều gì khi kiểm tra việc nhận phản hồi?',
 'Đúng số byte yêu cầu; không đòi mọi lần phải trùng một chuỗi mẫu.','Tài liệu minh họa các dãy kết quả khác nhau khi sinh dữ liệu ngẫu nhiên; chuỗi hiển thị là ví dụ.',
 'Bắt buộc luôn bằng mười byte 00.|Đó không phải yêu cầu của ví dụ sinh ngẫu nhiên.',
 'Bắt buộc bằng AID của applet.|Định danh không phải kết quả ngẫu nhiên được yêu cầu.',
 'Luôn là đúng chuỗi ký tự tên sinh viên.|Tên sinh viên là dữ liệu khác, không phải quy tắc sinh trong bài.')

group('extended')
Q(1,3,'ExtendedLength','Applet ví dụ khai báo hỗ trợ APDU mở rộng bằng cách nào?',
 'implements ExtendedLength từ javacardx.apdu.','Lớp ví dụ triển khai giao diện ExtendedLength để biểu thị hỗ trợ APDU mở rộng.',
 'Đổi tên lớp thành LongApplet là đủ.|Tên lớp không thay khai báo giao diện.',
 'Gọi Scanner trên thẻ.|Đây không phải API trong ví dụ applet.',
 'Chỉ thay SW thành 9001.|SW không thay khai báo hỗ trợ APDU mở rộng.')
Q(1,4,'getIncomingLength','Trong ví dụ, dùng gì để lấy tổng độ dài dữ liệu vào?',
 'apdu.getIncomingLength().','Ví dụ gán dataLen bằng getIncomingLength thay vì coi số byte của một lần nhận là tổng.',
 'apdu.getBuffer().length luôn là tổng dữ liệu.|Đây là sức chứa bộ đệm, có thể khác độ dài dữ liệu.',
 'Số trang của PDF.|Không liên quan dữ liệu APDU.',
 'JCSystem.isTransient(...)|API này truy vấn loại đối tượng, không lấy độ dài lệnh.')
Q(1,4,'getOffsetCdata','Ví dụ dùng phương thức nào xác định vị trí bắt đầu dữ liệu trong APDU buffer?',
 'apdu.getOffsetCdata().','dataOffset được lấy qua getOffsetCdata trong ví dụ xử lý dữ liệu dài.',
 'getIncomingLength().|Hàm này cho độ dài, không phải vị trí bắt đầu.',
 'beginTransaction().|Hàm này mở giao dịch.',
 'getShareableInterfaceObject().|Đây là lấy đối tượng chia sẻ, không xác định vị trí dữ liệu APDU.')
Q(2,2,'133','Phát biểu nào phản ánh đúng tài liệu về kích thước APDU buffer?',
 'Có mức tối thiểu 133 byte; không nên đồng nhất mọi triển khai với ví dụ JCOP 261 byte.','Bài phân biệt mức tối thiểu với kích thước cụ thể trên nền tảng JCOP được dùng làm ví dụ.',
 'Mọi thẻ đều bắt buộc đúng 261 byte.|261 là kích thước triển khai ví dụ, không phải khẳng định cho mọi thẻ.',
 'Mọi bộ đệm đều tự tăng bằng độ dài lệnh.|Tài liệu bàn về việc nhận từng phần vì bộ đệm giới hạn.',
 'APDU mở rộng không cần bộ đệm.|Ví dụ vẫn sử dụng APDU buffer để nhận và gửi.')
Q(2,3,'1024','MAX_SIZE=1024 trong applet ví dụ là gì?',
 'Giới hạn mảng dữ liệu do ví dụ applet chọn.','Ví dụ cấp mảng tạm theo MAX_SIZE; không vì vậy mà bộ đệm APDU hay mọi nền tảng có cùng kích thước 1024.',
 'Độ dài cố định của mọi lệnh APDU mở rộng.|Đó là giới hạn của ví dụ, không phải mọi lệnh đều dài 1024.',
 'Mã SW thành công.|Mã trạng thái thành công quen thuộc là 9000, không phải ý nghĩa MAX_SIZE.',
 'Số byte bắt buộc của AID.|MAX_SIZE ở đây dành cho dữ liệu, không cho AID.')
Q(2,2,'receiveBytes','Vì sao ví dụ có vòng lặp receiveBytes?',
 'Một lần nhận có thể chưa đủ dữ liệu, nên tiếp tục đến khi đạt tổng độ dài.','Bài nói số byte thực nhận có thể ít hơn không gian còn lại; không thể dùng một lần nhận làm bảo đảm đã đủ.',
 'Để tự động tạo nhiều applet giống nhau.|receiveBytes không cài đặt applet.',
 'Vì mỗi byte đều là một AID.|Dữ liệu vào không có quy tắc như vậy.',
 'Để đảo chiều sang gửi cho host.|receiveBytes vẫn là chiều nhận.')
Q(3,4,'SW_WRONG_LENGTH','Lệnh có dataLen lớn hơn MAX_SIZE. Theo ví dụ, applet xử lý thế nào trước khi sao chép?',
 'Ném ISOException với SW_WRONG_LENGTH.','Ví dụ chặn tổng độ dài vượt sức chứa mảng đích trước vòng sao chép.',
 'Cứ sao chép vượt mảng để tự mở rộng.|Mảng không tự mở rộng như vậy; ví dụ chủ động chặn.',
 'Đổi dataLen thành SW1.|Không có bước đổi độ dài thành trạng thái kiểu đó.',
 'Cài lại applet server.|Đây là lỗi độ dài dữ liệu, không phải yêu cầu cài lại SIO.')
Q(3,4,'pointer','Vận dụng vòng nhận: pointer ban đầu 0, nhận và sao chép 200 byte rồi 100 byte. Sau hai lần, pointer là bao nhiêu?',
 '300','Ví dụ tăng pointer thêm recvLen sau mỗi lần sao chép; 0+200+100=300.',
 '100|Đây chỉ là độ dài phần thứ hai, không phải tổng đã nhận.',
 '200|Bỏ sót phần thứ hai.',
 '0|Không cập nhật pointer sẽ ghi đè dữ liệu đầu, trái với ví dụ.')
Q(3,4,'arrayCopy','Tổng dữ liệu dài hơn APDU buffer nhưng vẫn trong MAX_SIZE: ví dụ tránh ghi đè phần đã nhận bằng cách nào?',
 'Sao chép mỗi phần sang mảng đích ở pointer rồi tăng pointer.','APDU buffer là vùng nhận từng phần; mảng đích tích lũy dữ liệu qua vị trí pointer.',
 'Luôn sao chép vào vị trí 0 của mảng đích.|Cách đó ghi đè dữ liệu các phần trước.',
 'Chỉ giữ phần cuối và bỏ phần đầu.|Ví dụ cần tích lũy toàn bộ dữ liệu.',
 'Đổi mảng đích thành hằng SW.|SW không thay vùng chứa dữ liệu.')
Q(3,5,'toSend','Vòng gửi cập nhật pointer += sendLen và toSend -= sendLen để làm gì?',
 'Theo dõi vị trí kế tiếp và số byte còn phải gửi.','Hai biến phối hợp giúp gửi các phần không lặp hoặc bỏ sót, và kết thúc khi không còn dữ liệu.',
 'Để pointer luôn quay về 0 sau mỗi phần.|Ví dụ tăng pointer, không đặt lại 0.',
 'Để gửi mã AID thay cho dữ liệu.|Đây là theo dõi dữ liệu phản hồi.',
 'Để bắt đầu một transaction mỗi byte.|Không có mục đích giao dịch trong hai phép cập nhật này.')

group('condition')
Q(1,1,'nhận chuỗi','Bài 1 trong đề điều kiện yêu cầu applet và host phối hợp thế nào?',
 'Applet nhận rồi trả đúng chuỗi; host in riêng mã NV, họ tên, phòng ban, ngày vào làm.','Đề nhấn mạnh chuỗi do máy chủ gửi và in riêng từng thông tin trên host; không bắt buộc cố định một bộ dữ liệu mẫu.',
 'Applet tự in trực tiếp lên màn hình PC không cần host nhận.|Đề nói thông tin được in trên màn hình host sau trao đổi.',
 'Chỉ nhận tên, bỏ ba trường còn lại.|Đề liệt kê đủ bốn trường.',
 'Bắt buộc chỉ chấp nhận một họ tên hardcode.|Đề yêu cầu nhận chuỗi do máy chủ gửi, không đóng cứng tên duy nhất.')
Q(1,1,"'E', 'M', 'P'",'Bài 3 quy định AID mặc định biểu diễn bằng chuỗi ký tự nào?',
 'EMPCARD01','Đề ghi mảng ký tự E,M,P,C,A,R,D,0,1 cho AID của applet.',
 'EMPCARD11|Sai phần hai ký tự cuối so với đề.',
 'DIEM_THI|Đây là ví dụ trong tài liệu install, không phải AID bài 3 đề điều kiện.',
 '9000|Đây là SW thành công, không phải AID được yêu cầu.')
Q(1,1,'Case 3','Menu bài 3: Case 3 và Case 4 lần lượt in gì?',
 'Phòng ban; toàn bộ thông tin.','Đề liệt kê Case 1 mã nhân viên, Case 2 họ tên, Case 3 phòng ban, Case 4 toàn bộ.',
 'Ngày vào làm; mã nhân viên.|Không đúng thứ tự menu trong đề.',
 'Khóa bí mật; khóa công khai.|Đây không phải menu thông tin nhân viên bài 3.',
 'Số dư; lịch sử nạp tiền.|Đề này không đưa menu nạp tiền.')
Q(2,1,'P1','Bài 4 sử dụng P1 của C-APDU để truyền thông tin gì cho luồng tra cứu?',
 'Mã nhân viên x cần tra cứu lương.','Đề yêu cầu lấy mã nhân viên từ tham số P1, client dùng mã đó trong lời gọi sang server.',
 'Toàn bộ chuỗi họ tên không giới hạn độ dài.|P1 là tham số header; đề dùng nó cho mã nhân viên x.',
 'Luôn là mức lương 15 triệu.|Đề không cố định P1 là mức lương đó.',
 'Tên file PDF.|P1 ở bài 4 phục vụ tra cứu mã nhân viên, không phải tên tài liệu.')
Q(2,2,'không','Bài 4: không tìm thấy mã nhân viên x trong server thì phản hồi phải thể hiện điều gì?',
 'Một mã SW thông báo lỗi theo yêu cầu đề.','Đề yêu cầu phản hồi lỗi khi không có mã nhân viên; việc chọn các mã lệnh được để cho người lập trình theo phần hướng dẫn.',
 'Luôn coi như tìm thấy với lương 0, không báo lỗi.|Không khớp yêu cầu thông báo lỗi khi không tồn tại.',
 'Tự tạo nhân viên mới mà không có lệnh thêm.|Đề không yêu cầu tự tạo trong luồng tra cứu.',
 'Luôn trả tên sinh viên thay vì trạng thái.|Đó không phải phản hồi tra cứu lỗi được yêu cầu.')
Q(2,2,'PIN','Bài 5 quy định PIN và số lần nhập sai tối đa thế nào?',
 'PIN gồm 4 chữ số, tối đa 3 lần sai và thông báo số lần còn lại.','Đề nêu trực tiếp độ dài PIN, giới hạn sai và thông báo số lần còn lại.',
 'PIN tùy ý 100 ký tự, không giới hạn sai.|Không khớp các ràng buộc đề bài.',
 'PIN cố định là mã SW 9000.|Đề không đồng nhất PIN với mã trạng thái.',
 'Không cần PIN trước khi ký.|Đề yêu cầu xác thực PIN trước chức năng ký.')
Q(3,2,'cài đặt','Bài 5: thời điểm tạo cặp khóa và yêu cầu sau reset được hiểu thế nào?',
 'Tạo cặp khóa một lần khi cài đặt, giữ khóa ổn định qua reset.','Đề phân biệt tạo khi cài đặt với hoạt động ký sau đó; reset không được làm thay đổi cặp khóa đã tạo.',
 'Sinh lại cặp khóa mỗi lần ký.|Trái yêu cầu tạo một lần khi cài đặt.',
 'Sinh lại khóa sau mọi reset là bắt buộc.|Trái yêu cầu giữ khóa qua reset.',
 'Gỡ cài đặt rồi cài lại chắc chắn vẫn là chính cặp khóa cũ.|Yêu cầu giữ qua reset không đồng nghĩa cam kết giữ qua gỡ và cài mới.')
Q(3,2,'công khai','Bài 5: host kiểm tra chữ ký do thẻ tạo bằng dữ liệu khóa nào?',
 'Khóa công khai xuất từ thẻ; khóa bí mật giữ trên thẻ để ký.','Đề phân công thẻ ký và host kiểm tra; phần khóa công khai được xuất để host xác minh.',
 'Xuất khóa bí mật cho mọi host rồi ký ở host.|Không đúng yêu cầu khóa bí mật dùng để ký trên thẻ.',
 'Dùng AID thay cho khóa kiểm tra.|AID là định danh ứng dụng, không thay khóa công khai.',
 'Chỉ kiểm tra SW là đủ để khẳng định chữ ký hợp lệ.|Đề còn yêu cầu kiểm tra chữ ký trên host, không chỉ xem trạng thái APDU.')
Q(3,1,'tempBuffer','Vận dụng bài 2: cần bộ đệm tạm, xóa nội dung sau khi dùng và tránh cấp phát trong process. Cách nào phù hợp nhất?',
 'Cấp mảng transient một lần khi khởi tạo, tái sử dụng và xóa nội dung sau khi dùng.','Đề yêu cầu tránh cấp phát trong process và viết lệnh xóa dữ liệu trong bộ đệm. Tài liệu bộ nhớ hướng dẫn cấp mảng tạm một lần, giữ tham chiếu; sự kiện deselect không thay việc xóa ngay sau dùng.',
 'Mỗi APDU new một mảng persistent rồi bỏ tham chiếu.|Trái yêu cầu tránh cấp phát trong process và mục đích bộ đệm tạm.',
 'Không cần xóa vì đặt tên tempBuffer là đủ.|Tên biến không xóa nội dung.',
 'Ghi dữ liệu vào AID của applet.|AID là định danh, không phải bộ đệm thông tin.',more=(('th2',2,'một lần'),))
Q(3,2,'Mã','Khi làm bài điều kiện, mã nhân viên và họ tên mặc định cần lấy theo nguyên tắc nào?',
 'Mã số và họ tên của sinh viên làm bài theo yêu cầu đề.','Đề quy định dùng thông tin sinh viên; dữ liệu mẫu của một người khác không tự trở thành thông tin của người nộp.',
 'Luôn giữ nguyên tên của tác giả một ví dụ.|Đề gắn thông tin với sinh viên làm bài.',
 'Chỉ dùng hai byte 90 00 làm họ tên.|Đây là mã trạng thái, không phải thông tin cá nhân.',
 'Tùy chọn bỏ cả mã và tên khỏi mọi bài.|Đề có yêu cầu thông tin sinh viên, không thể tự bỏ.')
