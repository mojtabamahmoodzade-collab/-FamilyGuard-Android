const $=s=>document.querySelector(s);
const demoChildren=[{id:1,name:"آراد",age:11,device:"گوشی اندروید",minutes:145},{id:2,name:"نیلا",age:8,device:"تبلت",minutes:92}];
let children=JSON.parse(localStorage.getItem("fg_children")||"null")||demoChildren;
let activePage="overview";
const titles={overview:"نمای کلی",children:"فرزندان",devices:"دستگاه‌ها",time:"زمان استفاده",safety:"امنیت اینترنت",location:"موقعیت مکانی",reports:"گزارش‌ها"};
const save=()=>localStorage.setItem("fg_children",JSON.stringify(children));
const esc=value=>String(value??"").replace(/[&<>"']/g,ch=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[ch]));
const faNum=n=>String(n).replace(/[0-9]/g,d=>"۰۱۲۳۴۵۶۷۸۹"[+d]);
function overview(){return `
<div class="stats-grid">
 <div class="stat-card"><div class="stat-head">تعداد فرزندان <span class="stat-icon">♧</span></div><div class="stat-value">${faNum(children.length)}</div><div class="stat-foot">پروفایل‌های ثبت‌شده در این مرورگر</div></div>
 <div class="stat-card"><div class="stat-head">دستگاه‌های نمونه <span class="stat-icon">▣</span></div><div class="stat-value">${faNum(children.length)}</div><div class="stat-foot">اتصال واقعی هنوز انجام نشده</div></div>
 <div class="stat-card"><div class="stat-head">میانگین زمان استفاده <span class="stat-icon">◷</span></div><div class="stat-value">۲ ساعت</div><div class="stat-foot">داده نمایشی برای پیش‌نمایش</div></div>
 <div class="stat-card"><div class="stat-head">وضعیت حفاظت <span class="stat-icon">◇</span></div><div class="stat-value">آزمایشی</div><div class="stat-foot">قوانین هنوز روی دستگاهی اعمال نمی‌شوند</div></div>
</div>
<div class="dashboard-grid"><div>
 <div class="panel"><div class="panel-head"><h3>نمای کلی فرزندان</h3><button class="secondary-btn" data-go="children">مشاهده همه</button></div><div class="child-list">${children.length?children.map(c=>`<div class="child-row"><div class="child-avatar">${esc(c.name).slice(0,1)}</div><div class="child-info"><b>${esc(c.name)}</b><small>${faNum(c.age)} سال • ${esc(c.device||"بدون دستگاه ثبت‌شده")}</small></div><span class="status">پروفایل فعال</span></div>`).join(""):'<div class="empty-state">هنوز فرزندی اضافه نشده است.</div>'}</div></div>
 <div class="panel"><div class="panel-head"><h3>زمان استفاده هفتگی</h3><span class="panel-sub">داده نمایشی</span></div><div class="bar-chart">${[38,58,43,78,62,92,55].map((v,i)=>`<div class="bar-wrap"><div class="bar" style="height:${v}%"></div><small>${["ش","ی","د","س","چ","پ","ج"][i]}</small></div>`).join("")}</div><div class="legend">▰ زمان استفاده نمونه — برای نمایش نمودار</div></div>
 </div><div>
 <div class="panel"><div class="panel-head"><h3>میانبرهای مدیریتی</h3></div><div class="quick-list"><div class="quick-item">◷ برنامه‌ریزی زمان استفاده <span>›</span></div><div class="quick-item">◇ تنظیم فیلتر اینترنت <span>›</span></div><div class="quick-item">⌖ مدیریت مناطق امن <span>›</span></div><div class="quick-item">▤ مشاهده گزارش فعالیت <span>›</span></div></div></div>
 <div class="panel"><div class="panel-head"><h3>وضعیت اتصال</h3><span class="panel-sub">دموی رابط کاربری</span></div><p class="muted" style="line-height:2">برای دریافت گزارش واقعی، لازم است برنامه همراه روی دستگاه فرزند نصب شود و اتصال با اطلاع او و مجوزهای سیستم‌عامل انجام شود.</p></div>
 </div></div>`}
function pageBody(){if(activePage==="overview")return overview();
if(activePage==="children")return `<h2 class="page-heading">مدیریت فرزندان</h2><p class="page-desc">پروفایل‌های آزمایشی خانواده را مدیریت کنید.</p><div class="cards-grid">${children.map(c=>`<div class="child-card"><div class="child-card-top"><div class="child-avatar">${esc(c.name).slice(0,1)}</div><div><h3>${esc(c.name)}</h3><p>${faNum(c.age)} ساله</p></div><span class="status">فعال</span></div><div class="child-meta"><span>▣ ${esc(c.device||"دستگاه ثبت نشده")}</span><span>◷ ${faNum(Math.floor(c.minutes/60))} ساعت و ${faNum(c.minutes%60)} دقیقه</span><button class="secondary-btn" data-delete-child="${c.id}" type="button">حذف پروفایل</button></div></div>`).join("")||'<div class="empty-state">هنوز پروفایلی ندارید. از دکمه افزودن فرزند استفاده کنید.</div>'}</div><p style="margin-top:18px"><button class="primary-btn" id="addChildInline">＋ افزودن فرزند</button></p>`;
const configs={
devices:["اتصال دستگاه","برای اتصال واقعی، نسخه همراه FamilyGuard باید روی دستگاه موردنظر نصب و با کد اتصال جفت‌سازی شود.","نمایش وضعیت اتصال دستگاه‌ها","ارسال درخواست اتصال با کد یک‌بارمصرف"],
time:["مدیریت زمان استفاده","قوانین زمان استفاده پس از اتصال مجاز دستگاه قابل اعمال خواهند بود.","محدودیت روزانه","برنامه خواب و استراحت","زمان‌بندی روزهای مدرسه"],
safety:["امنیت اینترنت","تنظیمات فیلتر باید شفاف، متناسب با سن و قابل توضیح برای فرزند باشند.","فیلتر وب‌سایت‌های نامناسب","فهرست سایت‌های مجاز","گزارش تلاش برای دسترسی"],
location:["موقعیت مکانی","موقعیت فقط با اطلاع کاربر دستگاه و پس از اعطای مجوز مکان قابل نمایش خواهد بود.","اشتراک‌گذاری موقعیت با رضایت","مناطق امن خانواده","اعلان ورود و خروج"],
reports:["گزارش‌های خانواده","این بخش پس از اتصال دستگاه و دریافت داده‌های مجاز فعال می‌شود.","گزارش زمان استفاده","خلاصه هفتگی","رویدادهای امنیتی"]};
const [heading,desc,...items]=configs[activePage];return `<h2 class="page-heading">${heading}</h2><p class="page-desc">${desc}</p><div class="panel">${items.map((item,i)=>`<div class="setting-row"><div><b>${item}</b><small>${i===0?"این گزینه در پیش‌نمایش قابل تغییر است.":"برای نسخه متصل برنامه آماده‌سازی می‌شود."}</small></div><button class="switch ${localStorage.getItem("fg_"+activePage+"_"+i)==="true"?"on":""}" data-toggle="${i}" aria-label="${item}"></button></div>`).join("")}</div>`}
function render(){ $("#pageTitle").textContent=titles[activePage];$("#pageContent").innerHTML=pageBody();document.querySelectorAll(".nav-item").forEach(b=>b.classList.toggle("active",b.dataset.page===activePage));document.querySelectorAll("[data-go]").forEach(b=>b.onclick=()=>navigate(b.dataset.go));const add=$("#addChildInline");if(add)add.onclick=openModal;}
function navigate(page){activePage=page;$("#sidebar").classList.remove("open");render();}
function openModal(){$("#modal").hidden=false;$("#childName").focus()}
function closeModal(){$("#modal").hidden=true;$("#childForm").reset()}
$("#navigation").addEventListener("click",e=>{const b=e.target.closest("[data-page]");if(b)navigate(b.dataset.page)});
$("#pageContent").addEventListener("click",e=>{
const del=e.target.closest("[data-delete-child]");
if(del){const id=Number(del.dataset.deleteChild);if(confirm("این پروفایل آزمایشی حذف شود؟")){children=children.filter(c=>c.id!==id);save();render();}return;}
const b=e.target.closest("[data-toggle]");if(b){const k="fg_"+activePage+"_"+b.dataset.toggle;const val=localStorage.getItem(k)!=="true";localStorage.setItem(k,String(val));b.classList.toggle("on",val)}});
$("#addChildTop").onclick=openModal;$("#addChildInline")?.addEventListener("click",openModal);$("#closeModal").onclick=closeModal;$("#cancelModal").onclick=closeModal;
$("#modal").addEventListener("click",e=>{if(e.target.id==="modal")closeModal();});
document.addEventListener("keydown",e=>{if(e.key==="Escape"&&!$("#modal").hidden)closeModal();});
$("#childForm").addEventListener("submit",e=>{e.preventDefault();children.push({id:Date.now(),name:$("#childName").value.trim(),age:Number($("#childAge").value),device:$("#childDevice").value.trim(),minutes:0});save();closeModal();navigate("children")});
$("#menuBtn").onclick=()=>$("#sidebar").classList.toggle("open");$("#dismissNotice").onclick=()=>$("#notice").remove();
$("#helpBtn").onclick=()=>alert("این نسخه پیش‌نمایش است. برای راه‌اندازی واقعی، ابتدا حساب امن و اتصال دستگاه‌ها پیاده‌سازی می‌شود.");
$("#notifBtn").onclick=()=>alert("در نسخه آزمایشی اعلان واقعی وجود ندارد.");
$("#logoutBtn").onclick=()=>alert("ورود و خروج واقعی در مرحله اتصال سامانه احراز هویت پیاده‌سازی می‌شود.");
render();