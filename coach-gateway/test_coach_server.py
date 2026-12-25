import unittest
import copy
from coach_server import validate,verify,output_schema,authenticated

REQUEST={"version":1,"goal":1,"level":1,"priority":1,"recovery":1,"slots":[
    {"key":"d0i0","day":0,"group":"Peito","current":"pec_deck","options":[{"id":"pec_deck","familiar":2},{"id":"home_wall","familiar":0}]},
    {"key":"d0i1","day":0,"group":"Peito","current":"home_pushup","options":[{"id":"home_pushup","familiar":1},{"id":"home_wall","familiar":0}]}]}
class GatewayTests(unittest.TestCase):
    def test_schema_and_valid_response(self):
        r=validate(copy.deepcopy(REQUEST))
        self.assertEqual(output_schema(r)["properties"]["choices"]["properties"]["d0i0"]["enum"],["pec_deck","home_wall"])
        self.assertEqual(verify(r,{"choices":{"d0i0":"home_wall","d0i1":"home_pushup"}})["choices"]["d0i0"],"home_wall")
    def test_reject_extra_fields_and_invalid_enum(self):
        with self.assertRaises(ValueError):validate({**REQUEST,"weight":90})
        r=copy.deepcopy(REQUEST);r["slots"][0]["options"][0]["id"]="untrusted content"
        with self.assertRaises(ValueError):validate(r)
        with self.assertRaises(ValueError):verify(REQUEST,{"choices":{"d0i0":"invented","d0i1":"home_pushup"}})
        with self.assertRaises(ValueError):verify(REQUEST,{"choices":{"d0i0":"home_wall","d0i1":"home_wall"}})
    def test_auth(self):
        self.assertTrue(authenticated("Bearer abc","abc"))
        self.assertFalse(authenticated("Bearer abc","xyz"))
        self.assertFalse(authenticated("Bearer ",""))

class HTTPGatewayTests(unittest.TestCase):
    def setUp(self):
        import os
        import coach_server as server
        import threading
        from unittest.mock import patch
        self.server_module=server
        self.env=patch.dict(os.environ,{"STRONGHI_COACH_TOKEN":"x"*40,"STRONGHI_DAILY_LIMIT":"20"})
        self.env.start()
        server.WINDOW.clear()
        self.http=server.ThreadingHTTPServer(("127.0.0.1",0),server.Handler)
        self.thread=threading.Thread(target=self.http.serve_forever,daemon=True)
        self.thread.start()
    def tearDown(self):
        self.http.shutdown();self.http.server_close();self.thread.join(timeout=2)
        self.server_module.WINDOW.clear()
        self.env.stop()
    def request(self,path,method="GET",body=None,auth=None,content_type="application/json"):
        import http.client,json
        c=http.client.HTTPConnection("127.0.0.1",self.http.server_port,timeout=3)
        headers={"Content-Type":content_type}
        if auth is not None: headers["Authorization"]="Bearer "+auth
        try:
            c.request(method,path,body=None if body is None else json.dumps(body),headers=headers)
            r=c.getresponse()
            return r.status,json.loads(r.read())
        finally:
            c.close()
    def test_health_and_authenticated_validation(self):
        from unittest.mock import patch
        with patch.object(self.server_module,"refine") as model:
            self.assertEqual(self.request("/healthz")[0],200)
            self.assertEqual(self.request("/")[0],404)
            self.assertEqual(self.request("/v1/coach/refine","POST",REQUEST)[0],401)
            self.assertEqual(self.request("/v1/coach/refine","POST",{**REQUEST,"weight":90},"x"*40)[0],400)
            self.assertEqual(self.request("/v1/coach/refine","POST",REQUEST,"x"*40,"text/plain")[0],415)
            model.assert_not_called()
            self.assertEqual(len(self.server_module.WINDOW),0)
            model.return_value={"choices":{"d0i0":"pec_deck","d0i1":"home_pushup"}}
            self.assertEqual(self.request("/v1/coach/refine","POST",REQUEST,"x"*40),(200,model.return_value))
            self.assertEqual(len(self.server_module.WINDOW),1)
    def test_daily_budget_and_provider_failure(self):
        from unittest.mock import patch
        import os
        with patch.dict(os.environ,{"STRONGHI_DAILY_LIMIT":"1"}),patch.object(self.server_module,"refine",side_effect=RuntimeError("sensitive provider error")) as model:
            self.assertEqual(self.request("/v1/coach/refine","POST",REQUEST,"x"*40),(502,{"error":"provider_unavailable"}))
            self.assertEqual(self.request("/v1/coach/refine","POST",REQUEST,"x"*40),(429,{"error":"rate_limit"}))
            self.assertEqual(model.call_count,1)

class ProviderContractTests(unittest.TestCase):
    def test_provider_request_and_validated_response(self):
        import io,os,json
        import coach_server as server
        from unittest.mock import patch,MagicMock
        expected={"choices":{"d0i0":"pec_deck","d0i1":"home_pushup"}}
        response={"status":"completed","output":[{"type":"message","content":[{"type":"output_text","text":json.dumps(expected)}]}]}
        upstream=MagicMock()
        upstream.open.return_value.__enter__.return_value=io.BytesIO(json.dumps(response).encode())
        with patch.dict(os.environ,{"OPENAI_API_KEY":"test-only-not-real","OPENAI_MODEL":"gpt-5.4-mini"}),patch.object(server.urllib.request,"build_opener",return_value=upstream):
            self.assertEqual(server.refine(REQUEST),expected)
            request=upstream.open.call_args.args[0]
            self.assertEqual(request.full_url,"https://api.openai.com/v1/responses")
            body=json.loads(request.data)
            self.assertFalse(body["store"])
            self.assertEqual(body["model"],"gpt-5.4-mini")
            self.assertTrue(body["text"]["format"]["strict"])
            self.assertEqual(json.loads(body["input"]),REQUEST)
    def test_incomplete_and_unlisted_choices_rejected(self):
        import io,os,json
        import coach_server as server
        from unittest.mock import patch,MagicMock
        bad_results=[{"status":"incomplete"}, {"status":"completed","output":[{"type":"message","content":[{"type":"output_text","text":json.dumps({"choices":{"d0i0":"invented","d0i1":"home_pushup"}})}]}]}]
        with patch.dict(os.environ,{"OPENAI_API_KEY":"test-only-not-real","OPENAI_MODEL":"gpt-5.4-mini"}):
            for response in bad_results:
                upstream=MagicMock()
                upstream.open.return_value.__enter__.return_value=io.BytesIO(json.dumps(response).encode())
                with patch.object(server.urllib.request,"build_opener",return_value=upstream),self.assertRaises(ValueError):
                    server.refine(REQUEST)

if __name__=="__main__":unittest.main()
