import onnx
from onnx import helper,numpy_helper
import numpy as np
m=onnx.load("voice.onnx")
nodes=[]
for x in m.graph.initializer:
 if x.data_type==1 and np.prod(x.dims)>512:
  name=x.name
  y=numpy_helper.to_array(x).astype(np.float16)
  assert np.isfinite(y).all()
  x.CopyFrom(numpy_helper.from_array(y,name+"__half"))
  nodes.append(helper.make_node("Cast",[x.name],[name],to=1))
existing=list(m.graph.node)
del m.graph.node[:]
m.graph.node.extend(nodes+existing)
onnx.checker.check_model(m)
onnx.save(m,"hebrew.onnx")
import onnxruntime as ort,json,torch
v=json.load(open("heb/vocab.json"))
def enc(s):
 ids=[0]
 for c in s:ids.extend([v[c],0])
 return torch.tensor([ids],dtype=torch.long)

sess=ort.InferenceSession("hebrew.onnx",providers=["CPUExecutionProvider"])
for s in ["שלום","פותח את המחשבון","הקראה בעברית פועלת עכשיו","אני קורא הודעה חדשה שקיבלתי הבוקר וכעת הכל עובד"]:
 x=sess.run(None,{"ids":enc(s).numpy()})[0]
 print(s,x.shape,np.abs(x).max(),np.std(x))
 assert np.isfinite(x).all() and np.std(x)>0.002 and x.size>2500
