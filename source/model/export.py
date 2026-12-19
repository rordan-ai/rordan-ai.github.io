import torch, numpy as np, json
from transformers import VitsModel
import onnxruntime as ort
torch.set_num_threads(2)
model=VitsModel.from_pretrained("heb",local_files_only=True).eval()
model.noise_scale=0.35
model.noise_scale_duration=0.3
class Speech(torch.nn.Module):
 def __init__(self):
  super().__init__()
  self.net=model
 def forward(self,ids):
  return self.net(input_ids=ids).waveform
v=json.load(open("heb/vocab.json"))
def enc(s):
 ids=[0]
 for c in s:ids.extend([v[c],0])
 return torch.tensor([ids],dtype=torch.long)
with torch.no_grad():
 torch.onnx.export(Speech().eval(),(enc("שלום עולם"),),"voice.onnx",input_names=["ids"],output_names=["wave"],opset_version=17,dynamic_axes={"ids":{1:"length"},"wave":{1:"duration"}})
sess=ort.InferenceSession("voice.onnx",providers=["CPUExecutionProvider"])
for s in ["שלום","פותח את המחשבון","הקראה בעברית פועלת עכשיו","אני קורא הודעה חדשה שקיבלתי הבוקר וכעת הכל עובד"]:
 x=sess.run(None,{"ids":enc(s).numpy()})[0]
 print(s,x.shape,np.abs(x).max(),np.std(x))
 assert np.isfinite(x).all() and np.std(x)>0.002 and x.size>2500
