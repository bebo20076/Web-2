import sys,re,subprocess,html
want=sys.argv[1];last='last' in sys.argv[2:];hold='hold' in sys.argv[2:]
x=subprocess.run(['adb','exec-out','uiautomator','dump','/dev/tty'],capture_output=True,text=True).stdout
hits=[]
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0);t=re.search(r' text="([^"]*)"',n).group(1);dsc=re.search(r'content-desc="([^"]*)"',n).group(1)
    if want in (html.unescape(t),html.unescape(dsc)):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups());hits.append(((a+c)//2,(b+d)//2))
if not hits: print('notfound',want,file=sys.stderr);sys.exit(0)
p=hits[-1] if last else hits[0];subprocess.run(['adb','shell','input','swipe',str(p[0]),str(p[1]),str(p[0]),str(p[1]),'1200'] if hold else ['adb','shell','input','tap',str(p[0]),str(p[1])])
